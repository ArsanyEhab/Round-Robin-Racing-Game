package racegame.events;

import racegame.model.RaceSnapshot;

/** A message from the race plus a snapshot of the race at that moment. Immutable. */
public final class RaceEvent {

    private final RaceEventType type;
    private final String message;
    private final RaceSnapshot snapshot;

    public RaceEvent(RaceEventType type, String message, RaceSnapshot snapshot) {
        this.type = type;
        this.message = message;
        this.snapshot = snapshot;
    }

    public RaceEventType getType()  { return type; }
    public String getMessage()      { return message; }
    public RaceSnapshot getSnapshot() { return snapshot; }
}
