package racegame.ui.console;

import racegame.events.RaceEvent;
import racegame.events.RaceEventType;
import racegame.events.RaceListener;
import racegame.model.BoostZone;
import racegame.model.CarSnapshot;
import racegame.model.Obstacle;
import racegame.model.ObstacleType;
import racegame.model.RaceResult;
import racegame.model.RaceSnapshot;
import racegame.model.Track;
import racegame.ui.ResultFormatter;
import racegame.util.Format;

import java.io.PrintStream;
import java.util.Arrays;

/**
 * Text view of the race. Prints every scheduling event and redraws the track
 * after every turn, for example:
 * <pre>
 *   Track | cycle 3 | last turn: Car B | weather: Rain | finish = 100.0
 *     Car A  |===========>.......o..............R.........|  30.0  WAITING
 *   > Car B  |=============>..........R.......o...........|  38.1  WAITING
 * </pre>
 */
public final class ConsoleView implements RaceListener {

    private static final int TRACK_WIDTH = 50;

    private final PrintStream out;

    public ConsoleView() {
        this(System.out);
    }

    public ConsoleView(PrintStream out) {
        this.out = out;
    }

    @Override
    public void onRaceEvent(RaceEvent event) {
        RaceSnapshot snapshot = event.getSnapshot();
        switch (event.getType()) {
            case STEP:
                return;                                   // too frequent for the console
            case RACE_STARTED:
                out.println(event.getMessage());
                printTrack(snapshot, "Starting grid");
                return;
            case CYCLE_STARTED:
                out.println();
                out.println(event.getMessage());
                return;
            case TURN_ENDED:
                out.println(prefix(snapshot) + event.getMessage());
                printTrack(snapshot, null);
                return;
            default:
                out.println(prefix(snapshot) + indent(event.getType()) + event.getMessage());
        }
    }

    public void printResults(RaceResult result) {
        out.println();
        out.println(ResultFormatter.format(result));
    }

    private void printTrack(RaceSnapshot snapshot, String title) {
        Track track = snapshot.getTrack();
        int lastId = snapshot.getLastCarId();
        out.println("   " + (title != null ? title : "Track")
                + " | cycle " + snapshot.getCycle()
                + " | last turn: " + (lastId < 0 ? "-" : snapshot.getCars().get(lastId).getName())
                + " | weather: " + snapshot.getWeather().getDisplayName()
                + " | finish = " + Format.num(track.getFinishDistance()));
        if (!track.getBoostZones().isEmpty()) {
            out.println("            " + boostZoneLine(track) + "   (+ boost zone, o oil, R rock)");
        }
        for (CarSnapshot car : snapshot.getCars()) {
            out.println(laneLine(car, track, car.getId() == lastId));
        }
    }

    private String laneLine(CarSnapshot car, Track track, boolean justRan) {
        int filled = column(car.getPosition(), track);
        char[] lane = new char[TRACK_WIDTH];
        for (int i = 0; i < TRACK_WIDTH; i++) {
            lane[i] = i < filled ? '=' : '.';
        }
        for (Obstacle obstacle : track.getObstacles()) {         // obstacles still ahead
            int i = column(obstacle.getPosition(), track);
            if (obstacle.getLane() == car.getId() && i > filled) {
                lane[i] = obstacle.getType() == ObstacleType.OIL_SPILL ? 'o' : 'R';
            }
        }
        lane[filled] = '>';
        String effects = car.effectsLabel();
        return String.format("  %s %-6s |%s| %6s  %-8s %s",
                justRan ? ">" : " ", car.getName(), new String(lane), Format.num(car.getPosition()),
                car.getStatus(), effects.isEmpty() ? "" : "[" + effects + "]");
    }

    /** A ruler that marks where the boost zones are. */
    private String boostZoneLine(Track track) {
        char[] line = new char[TRACK_WIDTH];
        Arrays.fill(line, ' ');
        for (BoostZone zone : track.getBoostZones()) {
            for (int i = column(zone.getStart(), track); i <= column(zone.getEnd(), track); i++) {
                line[i] = '+';
            }
        }
        return new String(line);
    }

    private static int column(double position, Track track) {
        return (int) Math.min(TRACK_WIDTH - 1, Math.round(position / track.getFinishDistance() * (TRACK_WIDTH - 1)));
    }

    private static String prefix(RaceSnapshot snapshot) {
        return "[cycle " + snapshot.getCycle() + "] ";
    }

    private static String indent(RaceEventType type) {
        return (type == RaceEventType.BONUS_EVENT) ? "   * " : "";
    }
}
