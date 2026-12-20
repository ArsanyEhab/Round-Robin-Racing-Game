package racegame.model;

/** What happened after a car tried to move one simulation step. */
public enum StepOutcome {
    /** Moved normally; the car may continue its quantum. */
    CONTINUE,
    /** Something (rock, breakdown) ended the turn early. */
    TURN_LOST,
    /** The car reached the finish line. */
    FINISHED,
    /** Rejected: it was not this car's turn, so nothing was changed. */
    NOT_YOUR_TURN
}
