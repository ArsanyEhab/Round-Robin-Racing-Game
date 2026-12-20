package racegame.model;

/** An obstacle placed at a fixed position in one lane of the track. Immutable. */
public final class Obstacle {

    private final ObstacleType type;
    private final int lane;          // = id of the car driving in that lane
    private final double position;

    public Obstacle(ObstacleType type, int lane, double position) {
        this.type = type;
        this.lane = lane;
        this.position = position;
    }

    public ObstacleType getType() { return type; }
    public int getLane()          { return lane; }
    public double getPosition()   { return position; }

    /** True if this car, moving from {@code from} to {@code to}, drives over this obstacle. */
    public boolean isHitBy(int carId, double from, double to) {
        return carId == lane && from < position && position <= to;
    }
}
