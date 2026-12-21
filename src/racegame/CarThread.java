package racegame;

/**
 * One thread per car: wait for the turn, drive one quantum, yield, repeat.
 * A car never moves on its own - only while it holds the turn.
 */
final class CarThread extends Thread {
    private final int carId;
    private final RaceState state;

    CarThread(int carId, RaceState state) {
        super("CarThread-" + (char) ('A' + carId));
        this.carId = carId;
        this.state = state;
    }

    @Override
    public void run() {
        try {
            while (state.awaitTurn(carId)) {                // sleeps until it is our turn
                try {
                    for (int step = 1; step <= state.config.quantum; step++) {
                        Thread.sleep(state.config.delayMs);  // driving time, OUTSIDE the lock
                        if (!state.driveOneStep(carId)) break; // finished or lost the turn
                    }
                } finally {
                    state.endTurn(carId);                    // ALWAYS yield, even if interrupted
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
