package racegame.events;

/** Everything the race can report to its views. */
public enum RaceEventType {
    RACE_STARTED,
    CYCLE_STARTED,
    TURN_STARTED,
    STEP,
    TURN_ENDED,
    TURN_SKIPPED,
    BONUS_EVENT,
    WEATHER_CHANGED,
    CAR_FINISHED,
    WINNER,
    STOP_REQUESTED,
    RACE_ENDED
}
