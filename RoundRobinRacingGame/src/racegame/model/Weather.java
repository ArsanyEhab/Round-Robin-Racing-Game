package racegame.model;

/** Weather conditions (bonus feature). Each one scales every car's speed. */
public enum Weather {
    CLEAR("Clear", 1.00),
    RAIN("Rain", 0.75),
    FOG("Fog", 0.60);

    private final String displayName;
    private final double speedFactor;

    Weather(String displayName, double speedFactor) {
        this.displayName = displayName;
        this.speedFactor = speedFactor;
    }

    public String getDisplayName() { return displayName; }
    public double getSpeedFactor() { return speedFactor; }
}
