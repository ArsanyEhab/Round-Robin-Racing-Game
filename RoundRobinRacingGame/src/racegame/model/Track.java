package racegame.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** The race track: finish line plus (optional) obstacles and boost zones. Immutable. */
public final class Track {

    private static final double BOOST_MULTIPLIER = 1.5;
    private static final int OBSTACLES_PER_LANE = 2;

    private final double finishDistance;
    private final List<Obstacle> obstacles;
    private final List<BoostZone> boostZones;

    public Track(double finishDistance, List<Obstacle> obstacles, List<BoostZone> boostZones) {
        this.finishDistance = finishDistance;
        this.obstacles = Collections.unmodifiableList(new ArrayList<>(obstacles));
        this.boostZones = Collections.unmodifiableList(new ArrayList<>(boostZones));
    }

    /**
     * Creates a track. With bonus features on, two boost zones (shared by all
     * lanes) and random obstacles in every lane are placed; otherwise the
     * track is empty.
     */
    public static Track create(double finishDistance, int laneCount, boolean withBonus, Random random) {
        if (!withBonus) {
            return new Track(finishDistance, List.of(), List.of());
        }
        double zoneLength = finishDistance * 0.10;
        List<BoostZone> zones = List.of(
                zoneAt(finishDistance * (0.20 + random.nextDouble() * 0.10), zoneLength),
                zoneAt(finishDistance * (0.55 + random.nextDouble() * 0.10), zoneLength));

        List<Obstacle> obstacles = new ArrayList<>();
        for (int lane = 0; lane < laneCount; lane++) {
            for (int i = 0; i < OBSTACLES_PER_LANE; i++) {
                // first obstacle in the first half of the track, second in the second half
                double position = finishDistance * (0.12 + i * 0.42 + random.nextDouble() * 0.36);
                ObstacleType type = random.nextBoolean() ? ObstacleType.OIL_SPILL : ObstacleType.ROCK;
                obstacles.add(new Obstacle(type, lane, round1(position)));
            }
        }
        return new Track(finishDistance, obstacles, zones);
    }

    private static BoostZone zoneAt(double start, double length) {
        return new BoostZone(round1(start), round1(start + length), BOOST_MULTIPLIER);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    public double getFinishDistance()      { return finishDistance; }
    public List<Obstacle> getObstacles()   { return obstacles; }
    public List<BoostZone> getBoostZones() { return boostZones; }

    /** Speed multiplier at a position: 1.0 normally, higher inside a boost zone. */
    public double boostMultiplierAt(double position) {
        for (BoostZone zone : boostZones) {
            if (zone.contains(position)) {
                return zone.getMultiplier();
            }
        }
        return 1.0;
    }
}
