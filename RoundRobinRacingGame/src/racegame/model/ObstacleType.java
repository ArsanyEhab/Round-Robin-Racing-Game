package racegame.model;

/** Kinds of obstacles on the track (bonus feature). */
public enum ObstacleType {
    /** Slows the car down for a few steps. */
    OIL_SPILL("Oil spill"),
    /** Ends the turn immediately and the car loses its next turn. */
    ROCK("Rock");

    private final String displayName;

    ObstacleType(String displayName) { this.displayName = displayName; }

    public String getDisplayName() { return displayName; }
}
