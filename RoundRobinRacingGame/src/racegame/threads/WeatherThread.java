package racegame.threads;

import racegame.core.RaceState;
import racegame.model.Weather;

import java.util.Random;

/**
 * Bonus feature: a separate thread that periodically changes the weather.
 *
 * <p>The new weather is written into the shared race state (under the lock)
 * and announced to all listeners. Car threads read the weather on every step,
 * so the change affects their very next move.
 */
public final class WeatherThread extends Thread {

    private final RaceState state;
    private final long intervalMs;
    private final Random random;   // used only by this thread

    public WeatherThread(RaceState state, long intervalMs, long seed) {
        super("WeatherThread");
        this.state = state;
        this.intervalMs = intervalMs;
        this.random = new Random(seed);
    }

    @Override
    public void run() {
        try {
            while (state.sleepUntilNextWeatherChange(nextInterval())) {
                state.changeWeather(pickDifferentWeather(state.getWeather()));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Interval varies between 75% and 125% of the configured value. */
    private long nextInterval() {
        return (long) (intervalMs * (0.75 + random.nextDouble() * 0.5));
    }

    private Weather pickDifferentWeather(Weather current) {
        Weather[] all = Weather.values();
        Weather next;
        do {
            next = all[random.nextInt(all.length)];
        } while (next == current);
        return next;
    }
}
