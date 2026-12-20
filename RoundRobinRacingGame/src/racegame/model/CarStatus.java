package racegame.model;

/** The possible states of a car thread, as required by the project. */
public enum CarStatus {
    /** Ready, waiting in the round-robin queue for its next turn. */
    WAITING,
    /** Currently holds the turn (the "CPU") and is moving. */
    RUNNING,
    /** Temporarily blocked (breakdown / rock): its next turn(s) will be skipped. */
    BLOCKED,
    /** Crossed the finish line: never scheduled again. */
    FINISHED
}
