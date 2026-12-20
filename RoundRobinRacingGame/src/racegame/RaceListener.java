package racegame;

/**
 * Observer for race events (console and GUI). It is called while the race lock
 * is held, so events arrive in order; implementations must be quick and never block.
 */
interface RaceListener {
    enum Event { START, CYCLE, TURN, STEP, YIELD, SKIP, BONUS, WEATHER, FINISH, END }

    void onEvent(Event event, String message, Snapshot snapshot);
}
