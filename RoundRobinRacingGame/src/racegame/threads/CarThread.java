package racegame.threads;

import racegame.core.RaceState;
import racegame.model.StepOutcome;

/**
 * One thread per car.
 *
 * <p>Life cycle:
 * <ol>
 *   <li>Block until the scheduler gives this car the turn.</li>
 *   <li>Drive up to {@code quantumSteps} steps (one move per step).</li>
 *   <li>Yield the turn back to the scheduler, then go back to step 1.</li>
 * </ol>
 * The loop ends when the race is over. The car thread never decides on its
 * own when to move: it only moves while it holds the turn.
 */
public final class CarThread extends Thread {

    private final int carId;
    private final RaceState state;
    private final int quantumSteps;
    private final long stepDelayMs;

    public CarThread(int carId, String carName, RaceState state, int quantumSteps, long stepDelayMs) {
        super("CarThread-" + carName.replace(' ', '-'));
        this.carId = carId;
        this.state = state;
        this.quantumSteps = quantumSteps;
        this.stepDelayMs = stepDelayMs;
    }

    @Override
    public void run() {
        try {
            while (state.awaitTurn(carId)) {   // blocks until it is our turn (or the race ends)
                driveOneQuantum();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // restore the flag and exit
        }
    }

    /** Uses the time slice. The turn is ALWAYS given back, even if interrupted. */
    private void driveOneQuantum() throws InterruptedException {
        try {
            for (int step = 1; step <= quantumSteps; step++) {
                simulateDrivingTime();
                StepOutcome outcome = state.driveOneStep(carId);
                if (outcome != StepOutcome.CONTINUE) {
                    break;   // finished, lost the turn, or (never) not our turn
                }
            }
        } finally {
            state.endTurn(carId);   // yield: wakes the scheduler
        }
    }

    /** One simulation step lasts stepDelayMs of real time (done outside the lock). */
    private void simulateDrivingTime() throws InterruptedException {
        if (stepDelayMs > 0) {
            Thread.sleep(stepDelayMs);
        }
    }
}
