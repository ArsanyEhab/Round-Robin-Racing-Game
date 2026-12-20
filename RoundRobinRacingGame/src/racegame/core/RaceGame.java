package racegame.core;

import racegame.config.RaceConfig;
import racegame.events.RaceListener;
import racegame.model.BoostZone;
import racegame.model.Car;
import racegame.model.Obstacle;
import racegame.model.RaceResult;
import racegame.model.Track;
import racegame.threads.RoundRobinScheduler;
import racegame.util.Format;

import java.util.List;
import java.util.Random;

/**
 * Builds one race (cars, track, rules, shared state) and runs it.
 * This is the single entry point used by Main and by the tests.
 */
public final class RaceGame {

    private final RaceConfig config;
    private final List<Car> cars;
    private final Track track;
    private final RaceState state;
    private final RoundRobinScheduler scheduler;

    public RaceGame(RaceConfig config) {
        this.config = config.copy();
        Random random = new Random(this.config.getRandomSeed());
        this.cars = CarFactory.createCars(this.config);
        this.track = Track.create(this.config.getFinishDistance(),
                this.config.getNumberOfCars(), this.config.isBonusEnabled(), random);
        RaceRules rules = new RaceRules(this.config.isBonusEnabled(), random);
        this.state = new RaceState(this.config, cars, track, rules);
        this.scheduler = new RoundRobinScheduler(this.config, state);
    }

    public void addListener(RaceListener listener) {
        state.addListener(listener);
    }

    /** Runs the whole race on the CALLING thread (the scheduler) and returns the result. */
    public RaceResult run() throws InterruptedException {
        return scheduler.runRace(describeSetup());
    }

    public void requestStop() {
        scheduler.requestStop();
    }

    public RaceState getState()               { return state; }
    public RaceConfig getConfig()             { return config.copy(); }
    public RoundRobinScheduler getScheduler() { return scheduler; }

    /** The initial race configuration, printed before the race starts. */
    public String describeSetup() {
        String nl = System.lineSeparator();
        StringBuilder sb = new StringBuilder();
        sb.append("================ INITIAL RACE CONFIGURATION ================").append(nl);
        sb.append(config.describe()).append(nl);
        sb.append("Cars (all start at position 0):").append(nl);
        for (Car car : cars) {
            sb.append("   ").append(car.getName())
              .append("  base speed = ").append(Format.num(car.getBaseSpeed())).append(" units/step").append(nl);
        }
        if (config.isBonusEnabled()) {
            sb.append("Boost zones:");
            for (BoostZone zone : track.getBoostZones()) {
                sb.append(" [").append(Format.num(zone.getStart())).append("-")
                  .append(Format.num(zone.getEnd())).append(" x").append(zone.getMultiplier()).append("]");
            }
            sb.append(nl).append("Obstacles (per lane):").append(nl);
            for (Car car : cars) {
                sb.append("   ").append(car.getName()).append(":");
                for (Obstacle obstacle : track.getObstacles()) {
                    if (obstacle.getLane() == car.getId()) {
                        sb.append("  ").append(obstacle.getType().getDisplayName())
                          .append(" @ ").append(Format.num(obstacle.getPosition()));
                    }
                }
                sb.append(nl);
            }
        }
        sb.append("Round-Robin order: ");
        for (int i = 0; i < cars.size(); i++) {
            sb.append(cars.get(i).getName()).append(i < cars.size() - 1 ? " -> " : " -> (repeat)");
        }
        sb.append(nl).append("============================================================");
        return sb.toString();
    }
}
