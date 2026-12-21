package racegame;

/**
 * One car. A Car is SHARED DATA: its fields are only read or written while
 * holding RaceState's lock. Views get an immutable Snapshot.CarView instead.
 */
final class Car {
    enum Status { WAITING, RUNNING, BLOCKED, FINISHED }

    final int id;
    final String name;
    final double speed;           // distance units per step

    double position = 0;
    Status status = Status.WAITING;
    int turns, rank, finishCycle; // rank 0 = not finished yet

    // Bonus effects
    int slowSteps, nitroSteps, skipTurns;
    String blockReason = "";
    Track.Weather seenWeather = Track.Weather.CLEAR;

    Car(int id, double speed) {
        this.id = id;
        this.name = "Car " + (char) ('A' + id);
        this.speed = speed;
    }

    boolean finished() {
        return status == Status.FINISHED;
    }

    Snapshot.CarView view() {
        return new Snapshot.CarView(id, name, position, status, turns, rank, finishCycle,
                slowSteps > 0, nitroSteps > 0, skipTurns);
    }
}
