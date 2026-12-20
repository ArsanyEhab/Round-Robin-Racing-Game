package racegame.core;

import racegame.config.RaceConfig;
import racegame.events.RaceEvent;
import racegame.events.RaceEventType;
import racegame.events.RaceListener;
import racegame.model.Car;
import racegame.model.CarSnapshot;
import racegame.model.CarStatus;
import racegame.model.RaceResult;
import racegame.model.RaceSnapshot;
import racegame.model.RaceStatus;
import racegame.model.StepOutcome;
import racegame.model.Track;
import racegame.model.TurnRecord;
import racegame.model.Weather;
import racegame.util.Format;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The shared race data and all synchronization objects (a <b>monitor</b>).
 *
 * <h2>Mutual exclusion</h2>
 * One {@link ReentrantLock} ({@code lock}) guards EVERY mutable field below and
 * every {@link Car} object. Threads never touch these fields directly; they
 * call the public methods of this class, and each method locks first.
 *
 * <h2>Signalling (no busy waiting)</h2>
 * <ul>
 *   <li>{@code turnStarted[i]}: car thread i blocks here until the scheduler
 *       sets {@code currentCarId = i} and signals it.</li>
 *   <li>{@code turnEnded}: the scheduler blocks here until the active car sets
 *       {@code turnInProgress = false} and signals it.</li>
 *   <li>{@code weatherTimer}: the weather thread sleeps here between weather
 *       changes; it is woken early when the race ends.</li>
 * </ul>
 * Every wait is inside a {@code while} loop that re-checks its condition, so
 * spurious wake-ups and "signal before wait" can never break the protocol.
 *
 * <h2>Who may move a car?</h2>
 * {@link #driveOneStep(int)} only changes a position if the caller's car id
 * equals {@code currentCarId}. Any other request is rejected and counted.
 */
public final class RaceState {

    public static final int NO_CAR = -1;

    // ------------------------------------------------ synchronization objects
    private final ReentrantLock lock = new ReentrantLock(true); // fair: FIFO lock hand-over
    private final Condition[] turnStarted;                      // one per car
    private final Condition turnEnded = lock.newCondition();
    private final Condition weatherTimer = lock.newCondition();

    // ------------------------------------------------ immutable after creation
    private final RaceConfig config;
    private final Track track;
    private final RaceRules rules;
    private final List<Car> cars;
    private final List<Integer> turnOrder;
    private final List<RaceListener> listeners = new CopyOnWriteArrayList<>();

    // ------------------------------------------------ shared data (guarded by lock)
    private RaceStatus raceStatus = RaceStatus.NOT_STARTED;
    private boolean raceOver = false;
    private boolean stopRequested = false;
    private int cycle = 0;
    private int currentCarId = NO_CAR;
    private int lastCarId = NO_CAR;
    private boolean turnInProgress = false;
    private double turnStartPosition = 0.0;
    private Weather weather = Weather.CLEAR;
    private final List<Car> finishingOrder = new ArrayList<>();
    private final List<TurnRecord> turnHistory = new ArrayList<>();

    // ------------------------------------------------ safety counters for the tests
    private int rejectedUpdates = 0;
    private int maxCarsRunningAtOnce = 0;

    public RaceState(RaceConfig config, List<Car> cars, Track track, RaceRules rules) {
        this.config = config;
        this.cars = Collections.unmodifiableList(new ArrayList<>(cars));
        this.track = track;
        this.rules = rules;

        this.turnStarted = new Condition[cars.size()];
        List<Integer> order = new ArrayList<>();
        for (int id = 0; id < cars.size(); id++) {
            turnStarted[id] = lock.newCondition();
            order.add(id);
        }
        this.turnOrder = Collections.unmodifiableList(order);
    }

    public void addListener(RaceListener listener) {
        listeners.add(listener);
    }

    public int getCarCount() {
        return cars.size();
    }

    /** The fixed cyclic Round-Robin order: car 0, 1, 2, ..., n-1, then again from 0. */
    public List<Integer> getTurnOrder() {
        return turnOrder;
    }

    // =====================================================================
    //  Scheduler side (called only by the main / scheduler thread)
    // =====================================================================

    public void startRace(String setupDescription) {
        lock.lock();
        try {
            raceStatus = RaceStatus.RUNNING;
            publish(RaceEventType.RACE_STARTED, setupDescription);
        } finally {
            lock.unlock();
        }
    }

    public void beginCycle(int newCycle) {
        lock.lock();
        try {
            cycle = newCycle;
            publish(RaceEventType.CYCLE_STARTED, "===== Round-Robin cycle " + newCycle + " =====");
        } finally {
            lock.unlock();
        }
    }

    /** True when the scheduler must stop handing out turns. */
    public boolean shouldEndRace() {
        lock.lock();
        try {
            boolean winnerFound = !finishingOrder.isEmpty();
            return stopRequested
                    || allCarsFinished()
                    || (config.isStopAtFirstWinner() && winnerFound);
        } finally {
            lock.unlock();
        }
    }

    public boolean isFinished(int carId) {
        lock.lock();
        try {
            return cars.get(carId).isFinished();
        } finally {
            lock.unlock();
        }
    }

    /**
     * If the car is blocked (rock / breakdown), it loses this turn: one skipped
     * turn is used up and true is returned so the scheduler moves on.
     */
    public boolean skipTurnIfBlocked(int carId) {
        lock.lock();
        try {
            Car car = cars.get(carId);
            if (car.getTurnsToSkip() == 0) {
                return false;
            }
            boolean stillBlocked = car.useSkippedTurn();
            car.setStatus(stillBlocked ? CarStatus.BLOCKED : CarStatus.WAITING);
            publish(RaceEventType.TURN_SKIPPED, "Scheduler skips " + car.getName()
                    + " (BLOCKED: " + car.getBlockReason() + ")"
                    + (stillBlocked ? " - still blocked next cycle" : " - ready again next cycle"));
            return true;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Gives the turn to one car and BLOCKS until that car yields.
     * This is the "context switch" of our Round-Robin scheduler.
     */
    public void runTurn(int carId) throws InterruptedException {
        lock.lock();
        try {
            Car car = cars.get(carId);
            currentCarId = carId;
            lastCarId = carId;
            turnInProgress = true;
            turnStartPosition = car.getPosition();
            publish(RaceEventType.TURN_STARTED, "Scheduler -> " + car.getName()
                    + " gets the turn (quantum = " + config.getQuantumSteps() + " steps)");

            turnStarted[carId].signal();          // wake exactly this car
            while (turnInProgress) {
                turnEnded.await();                // sleep until the car yields (no busy wait)
            }
        } finally {
            lock.unlock();
        }
    }

    /** Asks the scheduler to stop after the current turn (GUI "Stop" button). */
    public void requestStop() {
        lock.lock();
        try {
            if (raceStatus == RaceStatus.RUNNING && !stopRequested) {
                stopRequested = true;
                publish(RaceEventType.STOP_REQUESTED, "Stop requested - the race ends after the current turn");
            }
        } finally {
            lock.unlock();
        }
    }

    /** Marks the race as over and wakes every waiting thread so it can exit. */
    public void endRace() {
        lock.lock();
        try {
            raceOver = true;
            currentCarId = NO_CAR;
            raceStatus = stopRequested ? RaceStatus.STOPPED : RaceStatus.FINISHED;
            for (Condition condition : turnStarted) {
                condition.signalAll();
            }
            weatherTimer.signalAll();
            publish(RaceEventType.RACE_ENDED, endMessage());
        } finally {
            lock.unlock();
        }
    }

    // =====================================================================
    //  Car side (called only by CarThreads)
    // =====================================================================

    /**
     * Blocks the calling car thread until it is given the turn.
     *
     * @return true if the car now holds the turn, false if the race is over
     */
    public boolean awaitTurn(int carId) throws InterruptedException {
        lock.lock();
        try {
            while (!raceOver && currentCarId != carId) {
                turnStarted[carId].await();
            }
            if (raceOver) {
                return false;
            }
            cars.get(carId).setStatus(CarStatus.RUNNING);
            maxCarsRunningAtOnce = Math.max(maxCarsRunningAtOnce, countRunningCars());
            return true;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Moves the car one simulation step. Only the car whose turn is active is
     * allowed to change its position; any other caller is rejected.
     */
    public StepOutcome driveOneStep(int carId) {
        lock.lock();
        try {
            if (carId != currentCarId || !turnInProgress) {
                rejectedUpdates++;
                return StepOutcome.NOT_YOUR_TURN;
            }
            Car car = cars.get(carId);

            String weatherNotice = rules.noticeWeather(car, weather);
            if (weatherNotice != null) {
                publish(RaceEventType.BONUS_EVENT, weatherNotice);
            }

            double from = car.getPosition();
            double distance = rules.movementFor(car, weather, track);
            double to = Math.min(from + distance, track.getFinishDistance());
            car.moveTo(to);

            StepOutcome outcome;
            if (to >= track.getFinishDistance()) {
                finishCar(car);
                outcome = StepOutcome.FINISHED;
            } else {
                outcome = rules.afterStep(car, from, to, track,
                        message -> publish(RaceEventType.BONUS_EVENT, message));
            }
            publish(RaceEventType.STEP, car.getName() + " moves to " + Format.num(to));
            return outcome;
        } finally {
            lock.unlock();
        }
    }

    /** The car gives the turn back to the scheduler (end of its quantum). */
    public void endTurn(int carId) {
        lock.lock();
        try {
            if (carId != currentCarId) {
                return;  // not our turn (should never happen) - change nothing
            }
            Car car = cars.get(carId);
            car.countTurn();
            if (!car.isFinished()) {
                car.setStatus(car.getTurnsToSkip() > 0 ? CarStatus.BLOCKED : CarStatus.WAITING);
            }
            turnHistory.add(new TurnRecord(cycle, carId, turnStartPosition, car.getPosition()));

            currentCarId = NO_CAR;
            turnInProgress = false;
            publish(RaceEventType.TURN_ENDED, car.getName() + " yields the turn: "
                    + Format.num(turnStartPosition) + " -> " + Format.num(car.getPosition())
                    + " (+" + Format.num(car.getPosition() - turnStartPosition) + ")");

            turnEnded.signal();   // wake the scheduler
        } finally {
            lock.unlock();
        }
    }

    // =====================================================================
    //  Weather side (called only by the WeatherThread)
    // =====================================================================

    /**
     * Sleeps (without busy waiting) for the given time.
     *
     * @return true if the weather should change now, false if the race ended
     */
    public boolean sleepUntilNextWeatherChange(long millis) throws InterruptedException {
        lock.lock();
        try {
            long nanosLeft = TimeUnit.MILLISECONDS.toNanos(millis);
            while (!raceOver && nanosLeft > 0) {
                nanosLeft = weatherTimer.awaitNanos(nanosLeft);
            }
            return !raceOver;
        } finally {
            lock.unlock();
        }
    }

    public void changeWeather(Weather newWeather) {
        lock.lock();
        try {
            if (raceOver || newWeather == weather) {
                return;
            }
            weather = newWeather;
            publish(RaceEventType.WEATHER_CHANGED, "WEATHER changes to " + newWeather.getDisplayName()
                    + " (all cars: speed x" + newWeather.getSpeedFactor() + ")");
        } finally {
            lock.unlock();
        }
    }

    public Weather getWeather() {
        lock.lock();
        try {
            return weather;
        } finally {
            lock.unlock();
        }
    }

    // =====================================================================
    //  Read-only views
    // =====================================================================

    public RaceSnapshot snapshot() {
        lock.lock();
        try {
            List<CarSnapshot> carSnapshots = new ArrayList<>();
            for (Car car : cars) {
                carSnapshots.add(car.snapshot());
            }
            List<Integer> order = new ArrayList<>();
            for (Car car : finishingOrder) {
                order.add(car.getId());
            }
            return new RaceSnapshot(raceStatus, cycle, currentCarId, lastCarId, weather,
                    config.getQuantumSteps(), track, carSnapshots, order);
        } finally {
            lock.unlock();
        }
    }

    public RaceResult buildResult(int threadsCreated, boolean allThreadsTerminated) {
        lock.lock();
        try {
            List<CarSnapshot> order = new ArrayList<>();
            for (Car car : finishingOrder) {
                order.add(car.snapshot());
            }
            List<CarSnapshot> all = new ArrayList<>();
            for (Car car : cars) {
                all.add(car.snapshot());
            }
            boolean stoppedAtWinner = config.isStopAtFirstWinner() && !allCarsFinished() && !stopRequested;
            return new RaceResult(raceStatus, stoppedAtWinner, cycle, order, all,
                    new ArrayList<>(turnHistory), threadsCreated, allThreadsTerminated);
        } finally {
            lock.unlock();
        }
    }

    public List<TurnRecord> getTurnHistory() {
        lock.lock();
        try {
            return new ArrayList<>(turnHistory);
        } finally {
            lock.unlock();
        }
    }

    /** How many position updates were refused because it was not that car's turn. */
    public int getRejectedUpdates() {
        lock.lock();
        try {
            return rejectedUpdates;
        } finally {
            lock.unlock();
        }
    }

    /** Highest number of cars that were RUNNING at the same moment (must be 1). */
    public int getMaxCarsRunningAtOnce() {
        lock.lock();
        try {
            return maxCarsRunningAtOnce;
        } finally {
            lock.unlock();
        }
    }

    // =====================================================================
    //  Private helpers (caller must hold the lock)
    // =====================================================================

    private void finishCar(Car car) {
        finishingOrder.add(car);
        int rank = finishingOrder.size();
        car.markFinished(rank, cycle);
        if (rank == 1) {
            publish(RaceEventType.WINNER, "*** " + car.getName() + " crosses the finish line first and WINS! ***");
        } else {
            publish(RaceEventType.CAR_FINISHED, car.getName() + " finishes in " + Format.ordinal(rank) + " place");
        }
    }

    private boolean allCarsFinished() {
        return finishingOrder.size() == cars.size();
    }

    private int countRunningCars() {
        int running = 0;
        for (Car car : cars) {
            if (car.getStatus() == CarStatus.RUNNING) {
                running++;
            }
        }
        return running;
    }

    private String endMessage() {
        if (stopRequested) {
            return "Race STOPPED by the user after " + cycle + " cycle(s)";
        }
        if (allCarsFinished()) {
            return "Race FINISHED - all " + cars.size() + " cars crossed the line in " + cycle + " cycle(s)";
        }
        return "Race FINISHED - winner found, simulation stops immediately (stop-at-winner mode)";
    }

    /** Sends an event to all listeners. Caller holds the lock (keeps events in order). */
    private void publish(RaceEventType type, String message) {
        if (listeners.isEmpty()) {
            return;
        }
        RaceEvent event = new RaceEvent(type, message, snapshot());
        for (RaceListener listener : listeners) {
            listener.onRaceEvent(event);
        }
    }

}
