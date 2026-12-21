package racegame;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The track: finish line, two boost zones (all lanes) and two obstacles per lane. Immutable. */
final class Track {
    enum Weather {
        CLEAR(1.0), RAIN(0.75), FOG(0.6);
        final double factor;
        Weather(double factor) { this.factor = factor; }
    }

    /** OIL = half speed for 3 steps, ROCK = turn ends and the next turn is lost. */
    enum Kind { OIL, ROCK }

    record Obstacle(Kind kind, int lane, double position) {
        boolean hitBy(int carId, double from, double to) {
            return carId == lane && from < position && position <= to;
        }
    }

    record BoostZone(double start, double end) {
        boolean contains(double p) { return p >= start && p < end; }
    }

    static final double BOOST = 1.5;

    final double finish;
    final List<Obstacle> obstacles = new ArrayList<>();
    final List<BoostZone> zones = new ArrayList<>();

    Track(Config config, Random random) {
        finish = config.distance;
        if (!config.bonus) return;
        for (double base : new double[]{0.20, 0.55}) {
            double start = round(finish * (base + random.nextDouble() * 0.10));
            zones.add(new BoostZone(start, round(start + finish * 0.10)));
        }
        for (int lane = 0; lane < config.cars; lane++) {
            for (int i = 0; i < 2; i++) {   // one in each half of the track
                double position = round(finish * (0.12 + i * 0.42 + random.nextDouble() * 0.36));
                obstacles.add(new Obstacle(random.nextBoolean() ? Kind.OIL : Kind.ROCK, lane, position));
            }
        }
    }

    double boostAt(double position) {
        return zones.stream().anyMatch(z -> z.contains(position)) ? BOOST : 1.0;
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
