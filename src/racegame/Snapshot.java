package racegame;

import java.util.List;

/** An immutable copy of the whole race at one moment. Views and tests only ever see snapshots. */
record Snapshot(RaceState.Phase phase, int cycle, int currentCar, int lastCar, Track.Weather weather,
                int quantum, Track track, List<CarView> cars, List<Integer> finishOrder) {

    record CarView(int id, String name, double position, Car.Status status, int turns, int rank,
                   int finishCycle, boolean slowed, boolean nitro, int skipTurns,
                   long burstNanos, long finishNanos) {

        boolean finished() { return status == Car.Status.FINISHED; }

        String effects() {
            return ((nitro ? "NITRO " : "") + (slowed ? "SLOWED " : "")
                    + (skipTurns > 0 ? "SKIP x" + skipTurns : "")).trim();
        }
    }

    CarView current() {
        return currentCar < 0 ? null : cars.get(currentCar);
    }
}
