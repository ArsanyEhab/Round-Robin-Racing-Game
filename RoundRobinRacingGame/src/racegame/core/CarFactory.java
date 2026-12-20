package racegame.core;

import racegame.config.RaceConfig;
import racegame.model.Car;

import java.util.ArrayList;
import java.util.List;

/** Creates the cars for a race: unique names ("Car A", "Car B", ...) and base speeds. */
public final class CarFactory {

    /** Default base speeds (distance units per step), chosen so races are close. */
    private static final double[] DEFAULT_SPEEDS = {4.0, 3.6, 4.4, 3.2, 3.8, 4.2, 3.4, 3.0};

    private CarFactory() { }

    public static List<Car> createCars(RaceConfig config) {
        double[] custom = config.getCustomBaseSpeeds();
        List<Car> cars = new ArrayList<>();
        for (int id = 0; id < config.getNumberOfCars(); id++) {
            double speed = (custom != null && id < custom.length) ? custom[id] : DEFAULT_SPEEDS[id];
            cars.add(new Car(id, nameFor(id), speed));
        }
        return cars;
    }

    /** 0 -> "Car A", 1 -> "Car B", ... */
    public static String nameFor(int id) {
        return "Car " + (char) ('A' + id);
    }
}
