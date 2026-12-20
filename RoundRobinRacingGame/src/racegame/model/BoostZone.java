package racegame.model;

/** A stretch of track where cars move faster (bonus feature). Immutable. */
public final class BoostZone {

    private final double start;
    private final double end;
    private final double multiplier;

    public BoostZone(double start, double end, double multiplier) {
        this.start = start;
        this.end = end;
        this.multiplier = multiplier;
    }

    public double getStart()      { return start; }
    public double getEnd()        { return end; }
    public double getMultiplier() { return multiplier; }

    public boolean contains(double position) {
        return position >= start && position < end;
    }

    /** True if a car moving from {@code from} to {@code to} just entered the zone. */
    public boolean isEntered(double from, double to) {
        return from < start && start <= to;
    }
}
