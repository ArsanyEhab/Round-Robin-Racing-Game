package racegame.model;

import java.util.Collections;
import java.util.List;

/** An immutable picture of the whole race at one moment, used by the views. */
public final class RaceSnapshot {

    private final RaceStatus raceStatus;
    private final int cycle;
    private final int currentCarId;
    private final int lastCarId;
    private final Weather weather;
    private final int quantumSteps;
    private final Track track;
    private final List<CarSnapshot> cars;
    private final List<Integer> finishingOrderIds;

    public RaceSnapshot(RaceStatus raceStatus, int cycle, int currentCarId, int lastCarId, Weather weather,
                        int quantumSteps, Track track, List<CarSnapshot> cars,
                        List<Integer> finishingOrderIds) {
        this.raceStatus = raceStatus;
        this.cycle = cycle;
        this.currentCarId = currentCarId;
        this.lastCarId = lastCarId;
        this.weather = weather;
        this.quantumSteps = quantumSteps;
        this.track = track;
        this.cars = Collections.unmodifiableList(cars);
        this.finishingOrderIds = Collections.unmodifiableList(finishingOrderIds);
    }

    public RaceStatus getRaceStatus()          { return raceStatus; }
    public int getCycle()                      { return cycle; }
    /** Id of the car holding the turn, or -1 if none. */
    public int getCurrentCarId()               { return currentCarId; }
    /** Id of the car that had the most recent turn, or -1 before the first turn. */
    public int getLastCarId()                  { return lastCarId; }
    public Weather getWeather()                { return weather; }
    public int getQuantumSteps()               { return quantumSteps; }
    public Track getTrack()                    { return track; }
    public List<CarSnapshot> getCars()         { return cars; }
    public List<Integer> getFinishingOrderIds(){ return finishingOrderIds; }

    public CarSnapshot getCurrentCar() {
        return currentCarId >= 0 ? cars.get(currentCarId) : null;
    }
}
