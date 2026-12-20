package racegame.threads;

import racegame.config.RaceConfig;
import racegame.core.CarFactory;
import racegame.core.RaceState;
import racegame.model.RaceResult;

import java.util.ArrayList;
import java.util.List;

/**
 * The Round-Robin scheduler. It runs on the thread that calls
 * {@link #runRace(String)} - in this program that is always the MAIN thread.
 *
 * <pre>
 * repeat until the race must end:
 *     cycle++
 *     for each car in the fixed cyclic order (A, B, C, ...):
 *         finished?  -> skip it
 *         blocked?   -> it loses this turn, skip it
 *         otherwise  -> give it one quantum and wait until it yields
 * </pre>
 */
public final class RoundRobinScheduler {

    private static final long JOIN_TIMEOUT_MS = 5_000;

    private final RaceConfig config;
    private final RaceState state;
    private final List<Thread> workerThreads = new ArrayList<>();

    public RoundRobinScheduler(RaceConfig config, RaceState state) {
        this.config = config;
        this.state = state;
    }

    public RaceResult runRace(String setupDescription) throws InterruptedException {
        createAndStartThreads();
        state.startRace(setupDescription);

        int cycle = 0;
        while (!state.shouldEndRace()) {
            cycle++;
            state.beginCycle(cycle);
            for (int carId : state.getTurnOrder()) {
                if (state.shouldEndRace()) {
                    break;                       // e.g. winner found in stop-at-winner mode
                }
                if (state.isFinished(carId)) {
                    continue;                    // finished cars never get the CPU again
                }
                if (state.skipTurnIfBlocked(carId)) {
                    continue;                    // blocked car loses this turn
                }
                state.runTurn(carId);            // signal the car, wait until it yields
            }
        }

        state.endRace();                         // wake every waiting thread
        boolean allTerminated = joinAllThreads();
        return state.buildResult(workerThreads.size(), allTerminated);
    }

    /** Asks the race to stop after the current turn (safe to call from any thread). */
    public void requestStop() {
        state.requestStop();
    }

    public List<Thread> getWorkerThreads() {
        return new ArrayList<>(workerThreads);
    }

    private void createAndStartThreads() {
        for (int carId = 0; carId < state.getCarCount(); carId++) {
            workerThreads.add(new CarThread(carId, CarFactory.nameFor(carId), state,
                    config.getQuantumSteps(), config.getStepDelayMs()));
        }
        if (config.isBonusEnabled()) {
            workerThreads.add(new WeatherThread(state, config.getWeatherIntervalMs(),
                    config.getRandomSeed() + 1));
        }
        for (Thread thread : workerThreads) {
            thread.start();
        }
    }

    /** Joins every car thread and the weather thread. Returns true if all have ended. */
    private boolean joinAllThreads() throws InterruptedException {
        boolean allTerminated = true;
        for (Thread thread : workerThreads) {
            thread.join(JOIN_TIMEOUT_MS);
            if (thread.isAlive()) {              // should never happen; last resort
                thread.interrupt();
                thread.join(JOIN_TIMEOUT_MS);
            }
            allTerminated &= !thread.isAlive();
        }
        return allTerminated;
    }
}
