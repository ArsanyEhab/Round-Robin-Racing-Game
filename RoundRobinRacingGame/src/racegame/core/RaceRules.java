package racegame.core;

import racegame.model.BoostZone;
import racegame.model.Car;
import racegame.model.Obstacle;
import racegame.model.ObstacleType;
import racegame.model.StepOutcome;
import racegame.model.Track;
import racegame.model.Weather;

import java.util.Random;
import java.util.function.Consumer;

/**
 * The movement rule and all bonus mechanics, kept in one place.
 *
 * <p><b>Movement rule</b> (one simulation step):
 * <pre>
 *   move = baseSpeed                        (core rule)
 *        x weather factor                   (Clear 1.0, Rain 0.75, Fog 0.6)
 *        x boost-zone multiplier            (1.5 inside a zone)
 *        x nitro factor                     (2.0 for a few steps)
 *        x oil factor                       (0.5 for a few steps)
 * </pre>
 * With bonus features off, a car simply moves {@code baseSpeed} per step.
 *
 * <p>This class keeps no shared state of its own. Its methods are only called
 * by {@link RaceState} while the race lock is held, so the {@link Random}
 * object is never used by two threads at once.
 */
public final class RaceRules {

    public static final double OIL_FACTOR = 0.5;
    public static final int OIL_STEPS = 3;
    public static final int ROCK_LOST_TURNS = 1;
    public static final double NITRO_FACTOR = 2.0;
    public static final int NITRO_STEPS = 3;
    public static final double BREAKDOWN_CHANCE = 0.03;
    public static final double NITRO_CHANCE = 0.04;

    private final boolean bonusEnabled;
    private final Random random;

    public RaceRules(boolean bonusEnabled, Random random) {
        this.bonusEnabled = bonusEnabled;
        this.random = random;
    }

    public boolean isBonusEnabled() { return bonusEnabled; }

    /** Distance a car moves in its next step. Does not change anything. */
    public double movementFor(Car car, Weather weather, Track track) {
        double move = car.getBaseSpeed();
        if (!bonusEnabled) {
            return move;
        }
        move *= weather.getSpeedFactor();
        move *= track.boostMultiplierAt(car.getPosition());
        if (car.getBoostStepsLeft() > 0) move *= NITRO_FACTOR;
        if (car.getSlowStepsLeft() > 0)  move *= OIL_FACTOR;
        return move;
    }

    /**
     * Applies the effects of the step the car just made (from -> to):
     * temporary effects wear off, obstacles and boost zones are checked and a
     * random event may happen. Returns whether the car may keep driving.
     */
    public StepOutcome afterStep(Car car, double from, double to, Track track, Consumer<String> announce) {
        if (!bonusEnabled) {
            return StepOutcome.CONTINUE;
        }
        car.consumeEffectStep();

        for (BoostZone zone : track.getBoostZones()) {
            if (zone.isEntered(from, to)) {
                announce.accept(car.getName() + " enters a BOOST ZONE (x" + zone.getMultiplier() + " speed)");
            }
        }
        for (Obstacle obstacle : track.getObstacles()) {
            if (obstacle.isHitBy(car.getId(), from, to)) {
                StepOutcome outcome = hitObstacle(car, obstacle, announce);
                if (outcome != StepOutcome.CONTINUE) {
                    return outcome;
                }
            }
        }
        return rollRandomEvent(car, announce);
    }

    /** Returns a message the first time a car notices a new weather, otherwise null. */
    public String noticeWeather(Car car, Weather current) {
        if (!bonusEnabled || car.getLastSeenWeather() == current) {
            return null;
        }
        car.setLastSeenWeather(current);
        return car.getName() + " adapts to " + current.getDisplayName()
                + " (speed x" + current.getSpeedFactor() + ")";
    }

    private StepOutcome hitObstacle(Car car, Obstacle obstacle, Consumer<String> announce) {
        if (obstacle.getType() == ObstacleType.OIL_SPILL) {
            car.applySlowdown(OIL_STEPS);
            announce.accept(car.getName() + " hits an OIL SPILL at " + obstacle.getPosition()
                    + " -> speed halved for " + OIL_STEPS + " steps");
            return StepOutcome.CONTINUE;
        }
        car.block(ROCK_LOST_TURNS, "spun out on a rock");
        announce.accept(car.getName() + " hits a ROCK at " + obstacle.getPosition()
                + " -> turn ends and it loses its next turn");
        return StepOutcome.TURN_LOST;
    }

    private StepOutcome rollRandomEvent(Car car, Consumer<String> announce) {
        double roll = random.nextDouble();
        if (roll < BREAKDOWN_CHANCE) {
            int lostTurns = 1 + random.nextInt(2);
            car.block(lostTurns, "engine breakdown");
            announce.accept(car.getName() + " suffers an ENGINE BREAKDOWN -> loses " + lostTurns + " turn(s)");
            return StepOutcome.TURN_LOST;
        }
        if (roll < BREAKDOWN_CHANCE + NITRO_CHANCE && car.getBoostStepsLeft() == 0) {
            car.applyBoost(NITRO_STEPS);
            announce.accept(car.getName() + " fires NITRO -> double speed for " + NITRO_STEPS + " steps");
        }
        return StepOutcome.CONTINUE;
    }
}
