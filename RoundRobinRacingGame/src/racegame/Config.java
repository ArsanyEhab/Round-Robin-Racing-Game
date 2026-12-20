package racegame;

import java.util.Arrays;

/**
 * Race settings. The time quantum is measured in SIMULATION STEPS:
 * in one step a car moves once; each step also lasts delayMs of real time.
 */
final class Config {
    static final double[] DEFAULT_SPEEDS = {4.0, 3.6, 4.4, 3.2, 3.8, 4.2, 3.4, 3.0};

    int cars = 4;                 // 3..8
    double distance = 100;        // finish line
    int quantum = 3;              // steps per turn, 1..20
    int delayMs = 150;            // real milliseconds per step
    boolean bonus = true;         // obstacles, boost zones, weather, random events
    boolean stopAtWinner = false; // false = let every car finish
    long seed = System.currentTimeMillis();
    double[] speeds = DEFAULT_SPEEDS;
    boolean gui = true, ask = false, autostart = false;

    double speedOf(int carId) {
        return carId < speeds.length ? speeds[carId] : DEFAULT_SPEEDS[carId];
    }

    /** The weather changes about every two Round-Robin cycles. */
    long weatherIntervalMs() {
        return Math.max(250L, 2L * delayMs * quantum * cars);
    }

    Config validate() {
        check(cars >= 3 && cars <= 8, "Number of cars must be between 3 and 8");
        check(distance >= 10 && distance <= 10_000, "Finish distance must be between 10 and 10000");
        check(quantum >= 1 && quantum <= 20, "Quantum must be between 1 and 20 steps");
        check(delayMs >= 0 && delayMs <= 5_000, "Step delay must be between 0 and 5000 ms");
        check(Arrays.stream(speeds).allMatch(s -> s > 0), "Speeds must be positive");
        return this;
    }

    static Config parse(String[] args) {
        Config c = new Config();
        c.ask = args.length == 1 && args[0].equals("--console");   // console alone: ask the user
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--console"        -> c.gui = false;
                case "--gui"            -> c.gui = true;
                case "--no-bonus"       -> c.bonus = false;
                case "--stop-at-winner" -> c.stopAtWinner = true;
                case "--autostart"      -> c.autostart = true;
                case "--cars"           -> c.cars = Integer.parseInt(value(args, ++i));
                case "--distance"       -> c.distance = Double.parseDouble(value(args, ++i));
                case "--quantum"        -> c.quantum = Integer.parseInt(value(args, ++i));
                case "--delay"          -> c.delayMs = Integer.parseInt(value(args, ++i));
                case "--seed"           -> c.seed = Long.parseLong(value(args, ++i));
                case "--speeds"         -> c.speeds = Arrays.stream(value(args, ++i).split(","))
                                                 .mapToDouble(s -> Double.parseDouble(s.trim())).toArray();
                default -> throw new IllegalArgumentException("Unknown option: " + args[i]);
            }
        }
        return c.validate();
    }

    String describe() {
        return String.format("""
                Cars ............. %d
                Finish line ...... %.0f units
                Time quantum ..... %d simulation steps per turn (1 step = 1 move, %d ms real time)
                Bonus features ... %s
                End condition .... %s
                Random seed ...... %d""",
                cars, distance, quantum, delayMs,
                bonus ? "ON (obstacles, boost zones, weather thread, random events)" : "OFF",
                stopAtWinner ? "stop immediately when the winner is found" : "all cars complete the race",
                seed);
    }

    static final String USAGE = """
            Usage: java -jar RoundRobinRace.jar [options]
              --gui | --console    graphical mode (default) or console mode (--console alone asks for settings)
              --cars N             number of cars, 3-8 (default 4)
              --distance D         finish-line distance (default 100)
              --quantum Q          time quantum in simulation steps, 1-20 (default 3)
              --delay MS           real milliseconds per step (default 150)
              --speeds a,b,c       custom base speeds per car
              --no-bonus           no obstacles, boosts, weather or random events
              --stop-at-winner     stop as soon as the first car finishes
              --seed S             random seed (same seed = same race)
              --autostart          GUI only: start immediately""";

    private static String value(String[] args, int i) {
        if (i >= args.length) throw new IllegalArgumentException("Missing value after " + args[i - 1]);
        return args[i];
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }
}
