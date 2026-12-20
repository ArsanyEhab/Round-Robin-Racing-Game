package racegame.model;

/** Overall state of the race. */
public enum RaceStatus {
    NOT_STARTED,
    RUNNING,
    /** Ended normally (all cars finished, or winner found in stop-at-winner mode). */
    FINISHED,
    /** Ended early because the user pressed Stop. */
    STOPPED
}
