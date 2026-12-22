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
    long burstNanos;              // real time spent driving (holding the turn)
    long finishNanos;             // real time from the race start until this car finished

    // Bonus effects
    int slowSteps, nitroSteps, skipTurns;
    String blockReason = "";
    Track.Weather seenWeather = Track.Weather.CLEAR;

    Car(int id, double speed) {
        this.id = id;
        this.name = nameOf(id);
        this.speed = speed;
    }

    static String nameOf(int id) { return "Car " + (char) ('A' + id); }

    boolean finished() {
        return status == Status.FINISHED;
    }

    Snapshot.CarView view() {
        return new Snapshot.CarView(id, name, position, status, turns, rank, finishCycle,
                slowSteps > 0, nitroSteps > 0, skipTurns, burstNanos, finishNanos);
    }
}
