package racegame;

import racegame.RaceListener.Event;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * SHARED RACE DATA + ALL SYNCHRONIZATION (a monitor).
 *
 * <p>One {@link ReentrantLock} guards every mutable field below and every Car.
 * Threads never touch this data directly; they call the methods of this class,
 * and each method takes the lock first.
 *
 * <p>Signalling, no busy waiting (every await sits in a while loop that re-checks its condition):
 * <ul>
 *   <li>{@code turnStarted[i]} car thread i sleeps here until the scheduler gives it the turn</li>
 *   <li>{@code turnEnded}      the scheduler sleeps here until the active car yields</li>
 *   <li>{@code weatherTimer}   the weather thread sleeps here between weather changes</li>
 * </ul>
 */
final class RaceState {
    enum Phase { READY, RUNNING, FINISHED, STOPPED }

    /** One scheduling decision: which car ran in which cycle and how far it got. */
    record Turn(int cycle, int carId, double from, double to) {
        double distance() { return to - from; }
    }

    static final int NO_CAR = -1;
    static final double OIL_FACTOR = 0.5, NITRO_FACTOR = 2.0;
    static final double BREAKDOWN_CHANCE = 0.03, NITRO_CHANCE = 0.04;
    static final int EFFECT_STEPS = 3;

    // ---- synchronization objects
    private final ReentrantLock lock = new ReentrantLock(true);   // fair: FIFO hand-over
    private final Condition[] turnStarted;
    private final Condition turnEnded = lock.newCondition();
    private final Condition weatherTimer = lock.newCondition();

    // ---- fixed after construction
    final Config config;
    final Track track;
    private final List<Car> cars = new ArrayList<>();
    private final Random random;                                   // only used under the lock
    private final List<RaceListener> listeners = new CopyOnWriteArrayList<>();

    // ---- shared data (guarded by lock)
    private Phase phase = Phase.READY;
    private boolean raceOver, stopRequested, turnInProgress;
    private int cycle, currentCar = NO_CAR, lastCar = NO_CAR;
    private double turnStart;
    private long raceStartNanos, turnStartNanos;                   // real clock, for burst time and time taken
    private Track.Weather weather = Track.Weather.CLEAR;
    private final List<Car> finishOrder = new ArrayList<>();
    private final List<Turn> history = new ArrayList<>();
    private int rejectedMoves, maxRunning;                         // safety counters for the tests

    RaceState(Config config) {
        this.config = config;
        this.random = new Random(config.seed);
        this.track = new Track(config, random);
        this.turnStarted = new Condition[config.cars];
        for (int id = 0; id < config.cars; id++) {
            cars.add(new Car(id, config.speedOf(id)));
            turnStarted[id] = lock.newCondition();
        }
    }

    void addListener(RaceListener listener) { listeners.add(listener); }
    int carCount()                          { return cars.size(); }

    // ======================================================== scheduler side

    void start()               { withLock(() -> { phase = Phase.RUNNING; publish(Event.START, setupText()); raceStartNanos = System.nanoTime(); }); }
    void beginCycle(int c)     { withLock(() -> { cycle = c; publish(Event.CYCLE, "===== Round-Robin cycle " + c + " ====="); }); }
    boolean isFinished(int id) { return withLock(() -> cars.get(id).finished()); }

    boolean shouldEnd() {
        return withLock(() -> stopRequested || finishOrder.size() == cars.size()
                || (config.stopAtWinner && !finishOrder.isEmpty()));
    }

    /** A blocked car (rock / breakdown) loses this turn. Returns true if the turn was skipped. */
    boolean skipIfBlocked(int id) {
        return withLock(() -> {
            Car car = cars.get(id);
            if (car.skipTurns == 0) return false;
            car.skipTurns--;
            car.status = car.skipTurns > 0 ? Car.Status.BLOCKED : Car.Status.WAITING;
            publish(Event.SKIP, "Scheduler skips " + car.name + " (BLOCKED: " + car.blockReason + ")");
            return true;
        });
    }

    /** Gives the turn to one car and BLOCKS until it yields (the context switch). */
    void runTurn(int id) throws InterruptedException {
        lock.lock();
        try {
            currentCar = lastCar = id;
            turnInProgress = true;
            turnStart = cars.get(id).position;
            publish(Event.TURN, "Scheduler -> " + cars.get(id).name + " gets the turn (quantum = " + config.quantum + " steps)");
            turnStartNanos = System.nanoTime();
            turnStarted[id].signal();             // wake exactly this car
            while (turnInProgress) {
                turnEnded.await();                // sleep until the car yields
            }
        } finally {
            lock.unlock();
        }
    }

    void requestStop() {
        withLock(() -> {
            if (phase == Phase.RUNNING && !stopRequested) {
                stopRequested = true;
                publish(Event.BONUS, "Stop requested - the race ends after the current turn");
            }
        });
    }

    /** Marks the race as over and wakes EVERY waiting thread so it can exit. */
    void end() {
        withLock(() -> {
            raceOver = true;
            currentCar = NO_CAR;
            phase = stopRequested ? Phase.STOPPED : Phase.FINISHED;
            for (Condition c : turnStarted) c.signalAll();
            weatherTimer.signalAll();
            publish(Event.END, stopRequested ? "Race STOPPED by the user"
                    : finishOrder.size() == cars.size() ? "Race FINISHED - all cars crossed the line"
                    : "Race FINISHED - winner found, simulation stops immediately (stop-at-winner mode)");
        });
    }

    // ======================================================== car thread side

    /** Blocks until this car gets the turn. Returns false when the race is over. */
    boolean awaitTurn(int id) throws InterruptedException {
        lock.lock();
        try {
            while (!raceOver && currentCar != id) {
                turnStarted[id].await();          // sleeps, no busy waiting
            }
            if (raceOver) return false;
            cars.get(id).status = Car.Status.RUNNING;
            maxRunning = Math.max(maxRunning, (int) cars.stream().filter(c -> c.status == Car.Status.RUNNING).count());
            return true;
        } finally {
            lock.unlock();
        }
    }

    /** Moves the car one step. ONLY the car that holds the turn may change its position. */
    boolean driveOneStep(int id) {
        lock.lock();
        try {
            if (id != currentCar || !turnInProgress) {
                rejectedMoves++;
                return false;                     // not your turn: nothing changes
            }
            Car car = cars.get(id);
            if (config.bonus && car.seenWeather != weather) {
                car.seenWeather = weather;
                publish(Event.BONUS, car.name + " adapts to " + weather + " (speed x" + weather.factor + ")");
            }
            double from = car.position;
            double to = Math.min(from + movement(car), track.finish);
            car.position = to;

            boolean keepDriving;
            if (to >= track.finish) {
                finish(car);
                keepDriving = false;
            } else {
                keepDriving = applyBonusEffects(car, from, to);
            }
            publish(Event.STEP, car.name + " moves to " + fmt(to));
            return keepDriving;
        } finally {
            lock.unlock();
        }
    }

    /** The car gives the turn back to the scheduler. */
    void endTurn(int id) {
        lock.lock();
        try {
            if (id != currentCar) return;
            Car car = cars.get(id);
            car.turns++;
            if (!car.finished()) {                // finish() already closed the last burst of a finished car
                car.burstNanos += System.nanoTime() - turnStartNanos;
                car.status = car.skipTurns > 0 ? Car.Status.BLOCKED : Car.Status.WAITING;
            }
            history.add(new Turn(cycle, id, turnStart, car.position));
            currentCar = NO_CAR;
            turnInProgress = false;
            publish(Event.YIELD, car.name + " yields: " + fmt(turnStart) + " -> " + fmt(car.position)
                    + " (+" + fmt(car.position - turnStart) + ")");
            turnEnded.signal();                   // wake the scheduler
        } finally {
            lock.unlock();
        }
    }

    // ======================================================== weather thread side

    /** Sleeps for the given time (woken early at race end). Returns false when the race is over. */
    boolean sleepUntilWeatherChange(long millis) throws InterruptedException {
        lock.lock();
        try {
            long nanos = TimeUnit.MILLISECONDS.toNanos(millis);
            while (!raceOver && nanos > 0) {
                nanos = weatherTimer.awaitNanos(nanos);
            }
            return !raceOver;
        } finally {
            lock.unlock();
        }
    }

    void setWeather(Track.Weather w) {
        withLock(() -> {
            if (raceOver || w == weather) return;
            weather = w;
            publish(Event.WEATHER, "WEATHER changes to " + w + " (all cars: speed x" + w.factor + ")");
        });
    }

    Track.Weather weather() { return withLock(() -> weather); }

    // ======================================================== movement rule + bonus mechanics (lock held)

    /** move = speed x weather x boost zone x nitro x oil (only speed when bonus is off). */
    private double movement(Car car) {
        if (!config.bonus) return car.speed;
        return car.speed * weather.factor * track.boostAt(car.position)
                * (car.nitroSteps > 0 ? NITRO_FACTOR : 1) * (car.slowSteps > 0 ? OIL_FACTOR : 1);
    }

    /** Effects wear off, obstacles and boost zones are checked, a random event may happen. */
    private boolean applyBonusEffects(Car car, double from, double to) {
        if (!config.bonus) return true;
        if (car.slowSteps > 0) car.slowSteps--;
        if (car.nitroSteps > 0) car.nitroSteps--;

        for (Track.BoostZone zone : track.zones) {
            if (from < zone.start() && zone.start() <= to) {
                publish(Event.BONUS, car.name + " enters a BOOST ZONE (x" + Track.BOOST + " speed)");
            }
        }
        for (Track.Obstacle o : track.obstacles) {
            if (!o.hitBy(car.id, from, to)) continue;
            if (o.kind() == Track.Kind.OIL) {
                car.slowSteps = EFFECT_STEPS;
                publish(Event.BONUS, car.name + " hits an OIL SPILL at " + o.position() + " -> half speed for 3 steps");
            } else {
                block(car, 1, "spun out on a rock");
                publish(Event.BONUS, car.name + " hits a ROCK at " + o.position() + " -> turn ends, loses next turn");
                return false;
            }
        }
        double roll = random.nextDouble();
        if (roll < BREAKDOWN_CHANCE) {
            int lost = 1 + random.nextInt(2);
            block(car, lost, "engine breakdown");
            publish(Event.BONUS, car.name + " suffers an ENGINE BREAKDOWN -> loses " + lost + " turn(s)");
            return false;
        }
        if (roll < BREAKDOWN_CHANCE + NITRO_CHANCE && car.nitroSteps == 0) {
            car.nitroSteps = EFFECT_STEPS;
            publish(Event.BONUS, car.name + " fires NITRO -> double speed for 3 steps");
        }
        return true;
    }

    private void block(Car car, int turns, String reason) {
        car.skipTurns = turns;
        car.blockReason = reason;
    }

    private void finish(Car car) {
        long now = System.nanoTime();
        car.burstNanos += now - turnStartNanos;
        car.finishNanos = now - raceStartNanos;
        finishOrder.add(car);
        car.status = Car.Status.FINISHED;
        car.rank = finishOrder.size();
        car.finishCycle = cycle;
        car.slowSteps = car.nitroSteps = car.skipTurns = 0;
        publish(Event.FINISH, car.rank == 1 ? "*** " + car.name + " crosses the finish line first and WINS! ***"
                : car.name + " finishes in place " + car.rank);
    }

    // ======================================================== read-only views

    Snapshot snapshot() {
        return withLock(() -> new Snapshot(phase, cycle, currentCar, lastCar, weather, config.quantum, track,
                cars.stream().map(Car::view).toList(), finishOrder.stream().map(c -> c.id).toList()));
    }

    List<Turn> history()      { return withLock(() -> List.copyOf(history)); }
    int rejectedMoves()       { return withLock(() -> rejectedMoves); }
    int maxCarsRunningAtOnce(){ return withLock(() -> maxRunning); }

    String setupText() {
        StringBuilder sb = new StringBuilder("================ INITIAL RACE CONFIGURATION ================\n");
        sb.append(config.describe()).append("\nCars (all start at position 0):\n");
        for (Car car : cars) {
            sb.append("   ").append(car.name).append("  speed = ").append(fmt(car.speed)).append(" units/step");
            for (Track.Obstacle o : track.obstacles) {
                if (o.lane() == car.id) sb.append("   ").append(o.kind()).append(" @ ").append(o.position());
            }
            sb.append('\n');
        }
        for (Track.BoostZone z : track.zones) {
            sb.append("Boost zone ").append(z.start()).append(" - ").append(z.end()).append(" (x").append(Track.BOOST).append(")\n");
        }
        sb.append("Round-Robin order: ");
        cars.forEach(c -> sb.append(c.name).append(" -> "));
        return sb.append("(repeat)\n============================================================").toString();
    }

    // ======================================================== helpers

    /** Caller holds the lock, so listeners see events in the exact order they happened. */
    private void publish(Event event, String message) {
        if (listeners.isEmpty()) return;
        Snapshot s = snapshot();
        for (RaceListener l : listeners) l.onEvent(event, message, s);
    }

    private <T> T withLock(Supplier<T> action) {
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    private void withLock(Runnable action) {
        withLock(() -> { action.run(); return null; });
    }

    static String fmt(double v) {
        return String.format(java.util.Locale.US, "%.1f", v);
    }
}
