package racegame;

import java.util.Random;

/** Bonus: a separate thread that changes the weather at random intervals until the race ends. */
final class WeatherThread extends Thread {
    private final RaceState state;
    private final Random random;   // used only by this thread

    WeatherThread(RaceState state) {
        super("WeatherThread");
        this.state = state;
        this.random = new Random(state.config.seed + 1);
    }

    @Override
    public void run() {
        long interval = state.config.weatherIntervalMs();
        try {
            while (state.sleepUntilWeatherChange((long) (interval * (0.75 + random.nextDouble() * 0.5)))) {
                Track.Weather[] all = Track.Weather.values();
                Track.Weather next;
                do {
                    next = all[random.nextInt(all.length)];
                } while (next == state.weather());
                state.setWeather(next);    // cars use the new weather on their next step
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
