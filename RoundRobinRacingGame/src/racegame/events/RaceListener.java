package racegame.events;

/**
 * Observer for race events (console view, GUI view, ...).
 *
 * <p>Listeners are called while the race lock is held, so that events arrive
 * in exactly the order they happened. Implementations must therefore be quick
 * and must never block (the GUI just queues the work on the Swing thread).
 */
@FunctionalInterface
public interface RaceListener {
    void onRaceEvent(RaceEvent event);
}
