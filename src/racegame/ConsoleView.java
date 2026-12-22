package racegame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import static racegame.RaceState.fmt;

/** Text view: prints every scheduling event and redraws the track after every turn. */
final class ConsoleView implements RaceListener {
    private static final int WIDTH = 50;

    @Override
    public void onEvent(Event event, String message, Snapshot s) {
        switch (event) {
            case STEP -> { }                                         // too frequent to print
            case START -> { System.out.println(message); printTrack(s); }
            case CYCLE -> System.out.println("\n" + message);
            case YIELD -> { System.out.println("[cycle " + s.cycle() + "] " + message); printTrack(s); }
            case BONUS -> System.out.println("[cycle " + s.cycle() + "]    * " + message);
            default -> System.out.println("[cycle " + s.cycle() + "] " + message);
        }
    }

    private void printTrack(Snapshot s) {
        Track track = s.track();
        System.out.println("   Track | cycle " + s.cycle() + " | last turn: "
                + (s.lastCar() < 0 ? "-" : s.cars().get(s.lastCar()).name())
                + " | weather: " + s.weather() + " | finish = " + fmt(track.finish));
        if (!track.zones.isEmpty()) {
            char[] ruler = new char[WIDTH];
            Arrays.fill(ruler, ' ');
            for (Track.BoostZone z : track.zones) {
                for (int i = col(z.start(), track); i <= col(z.end(), track); i++) ruler[i] = '+';
            }
            System.out.println("            " + new String(ruler) + "   (+ boost zone, o oil, R rock)");
        }
        for (Snapshot.CarView car : s.cars()) {
            int pos = col(car.position(), track);
            char[] lane = new char[WIDTH];
            for (int i = 0; i < WIDTH; i++) lane[i] = i < pos ? '=' : '.';
            for (Track.Obstacle o : track.obstacles) {              // obstacles still ahead
                if (o.lane() == car.id() && col(o.position(), track) > pos) {
                    lane[col(o.position(), track)] = o.kind() == Track.Kind.OIL ? 'o' : 'R';
                }
            }
            lane[pos] = '>';
            String fx = car.effects();
            System.out.printf("  %s %-6s |%s| %6s  %-8s %s%n", car.id() == s.lastCar() ? ">" : " ", car.name(),
                    new String(lane), fmt(car.position()), car.status(), fx.isEmpty() ? "" : "[" + fx + "]");
        }
    }

    private static int col(double position, Track track) {
        return (int) Math.min(WIDTH - 1, Math.round(position / track.finish * (WIDTH - 1)));
    }

    /** Final results table (also shown in the GUI log). */
    static String results(Scheduler.Result r) {
        Snapshot s = r.finalState();
        List<Snapshot.CarView> ranked = new ArrayList<>();
        s.finishOrder().forEach(id -> ranked.add(s.cars().get(id)));
        s.cars().stream().filter(c -> !c.finished())
                .sorted(Comparator.comparingDouble(Snapshot.CarView::position).reversed()).forEach(ranked::add);

        StringBuilder sb = new StringBuilder("\n=============================== RACE RESULTS ==============================\n");
        sb.append("Winner: ").append(ranked.get(0).finished() ? ranked.get(0).name() : "none").append('\n');
        if (s.phase() == RaceState.Phase.STOPPED) sb.append("(Race was stopped by the user)\n");
        else if (ranked.stream().anyMatch(c -> !c.finished())) sb.append("(Simulation stopped immediately after the winner was found)\n");
        sb.append(String.format("%nPlace  Car      Final position  Finish cycle  Turns  Burst time  Time taken%n"));
        sb.append("---------------------------------------------------------------------------\n");
        for (Snapshot.CarView c : ranked) {
            sb.append(String.format("%-6s %-8s %-15s %-13s %-6d %-11s %s%n", c.finished() ? "#" + c.rank() : "DNF", c.name(),
                    fmt(c.position()), c.finished() ? c.finishCycle() : "-", c.turns(),
                    seconds(c.burstNanos()), c.finished() ? seconds(c.finishNanos()) : "-"));
        }
        sb.append("---------------------------------------------------------------------------\n");
        sb.append("Burst time = time spent driving.  Time taken = race start to finish line.\n");
        sb.append("Round-Robin cycles: ").append(s.cycle()).append("   |   Turns given: ").append(r.history().size()).append('\n');
        sb.append("Thread cleanup: ").append(r.threads()).append(" worker thread(s) joined - ")
          .append(r.allJoined() ? "ALL TERMINATED SAFELY" : "WARNING: some threads still alive").append('\n');
        return sb.append("===========================================================================").toString();
    }

    private static String seconds(long nanos) {
        return String.format(Locale.US, "%.3f s", nanos / 1e9);
    }

    /** Asks for the settings in the terminal ("--console" with no other options). */
    static void ask(Config c) {
        Scanner in = new Scanner(System.in);
        System.out.println("=== Round-Robin Racing Game - setup (press Enter to keep the default) ===");
        c.cars = askInt(in, "Number of cars (3-8)", c.cars);
        c.validate();                                                // the speed questions need a valid car count
        double[] speeds = new double[c.cars];
        for (int id = 0; id < c.cars; id++) {
            speeds[id] = askSpeed(in, "Speed of " + Car.nameOf(id) + " (units per step)", c.speedOf(id));
        }
        c.speeds = speeds;
        c.distance = askInt(in, "Finish-line distance", (int) c.distance);
        c.quantum = askInt(in, "Time quantum (steps per turn)", c.quantum);
        c.delayMs = askInt(in, "Real milliseconds per step", c.delayMs);
        c.bonus = askYes(in, "Enable bonus features?", c.bonus);
        c.stopAtWinner = askYes(in, "Stop as soon as the winner finishes?", c.stopAtWinner);
        c.validate();
    }

    private static int askInt(Scanner in, String question, int def) {
        while (true) {
            System.out.print(question + " [" + def + "]: ");
            String line = in.hasNextLine() ? in.nextLine().trim() : "";
            if (line.isEmpty()) return def;
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("  Please type a whole number.");
            }
        }
    }

    private static double askSpeed(Scanner in, String question, double def) {
        while (true) {
            System.out.print(question + " [" + def + "]: ");
            String line = in.hasNextLine() ? in.nextLine().trim() : "";
            if (line.isEmpty()) return def;
            try {
                double speed = Double.parseDouble(line);
                if (speed > 0) return speed;
            } catch (NumberFormatException e) {
                // fall through to the hint below
            }
            System.out.println("  Please type a number greater than 0.");
        }
    }

    private static boolean askYes(Scanner in, String question, boolean def) {
        System.out.print(question + " (y/n) [" + (def ? "y" : "n") + "]: ");
        String line = in.hasNextLine() ? in.nextLine().trim().toLowerCase() : "";
        return line.isEmpty() ? def : line.startsWith("y");
    }
}
