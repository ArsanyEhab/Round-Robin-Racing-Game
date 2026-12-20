package racegame.config;

import java.util.Arrays;

/**
 * All settings for one race.
 *
 * <p>Values are validated when they are set, so the rest of the program can
 * trust them. The <b>time quantum</b> is measured in <b>simulation steps</b>:
 * during one step a car moves once (its speed in distance units). Each step
 * also takes {@code stepDelayMs} milliseconds of real time so the race can be
 * watched. Example: quantum = 3 steps and delay = 150 ms means every turn lets
 * a car move 3 times and lasts about 450 ms.
 */
public final class RaceConfig {

    public static final int MIN_CARS = 3;
    public static final int MAX_CARS = 8;
    public static final int MIN_QUANTUM = 1;
    public static final int MAX_QUANTUM = 20;

    private int numberOfCars = 4;
    private double finishDistance = 100.0;
    private int quantumSteps = 3;
    private int stepDelayMs = 150;
    private boolean bonusEnabled = true;
    private boolean stopAtFirstWinner = false;
    private long randomSeed = System.currentTimeMillis();
    private double[] customBaseSpeeds = null;

    private boolean guiMode = true;
    private boolean interactive = false;
    private boolean autoStart = false;

    /** Returns an independent copy (used so the GUI can start a fresh race). */
    public RaceConfig copy() {
        RaceConfig c = new RaceConfig();
        c.numberOfCars = numberOfCars;
        c.finishDistance = finishDistance;
        c.quantumSteps = quantumSteps;
        c.stepDelayMs = stepDelayMs;
        c.bonusEnabled = bonusEnabled;
        c.stopAtFirstWinner = stopAtFirstWinner;
        c.randomSeed = randomSeed;
        c.customBaseSpeeds = customBaseSpeeds == null ? null : customBaseSpeeds.clone();
        c.guiMode = guiMode;
        c.interactive = interactive;
        c.autoStart = autoStart;
        return c;
    }

    // ------------------------------------------------------------------ getters

    public int getNumberOfCars()        { return numberOfCars; }
    public double getFinishDistance()   { return finishDistance; }
    public int getQuantumSteps()        { return quantumSteps; }
    public int getStepDelayMs()         { return stepDelayMs; }
    public boolean isBonusEnabled()     { return bonusEnabled; }
    public boolean isStopAtFirstWinner(){ return stopAtFirstWinner; }
    public long getRandomSeed()         { return randomSeed; }
    public boolean isGuiMode()          { return guiMode; }
    public boolean isInteractive()      { return interactive; }
    public boolean isAutoStart()        { return autoStart; }

    /** Custom speeds (may be shorter than the number of cars), or null. */
    public double[] getCustomBaseSpeeds() {
        return customBaseSpeeds == null ? null : customBaseSpeeds.clone();
    }

    /** How often the weather thread changes the weather: about every two Round-Robin cycles. */
    public long getWeatherIntervalMs() {
        long oneCycleMs = (long) stepDelayMs * quantumSteps * numberOfCars;
        return Math.max(250L, oneCycleMs * 2L);
    }

    // ------------------------------------------------------------------ setters

    public void setNumberOfCars(int cars) {
        require(cars >= MIN_CARS && cars <= MAX_CARS,
                "Number of cars must be between " + MIN_CARS + " and " + MAX_CARS);
        this.numberOfCars = cars;
    }

    public void setFinishDistance(double distance) {
        require(distance >= 10 && distance <= 10_000, "Finish distance must be between 10 and 10000");
        this.finishDistance = distance;
    }

    public void setQuantumSteps(int steps) {
        require(steps >= MIN_QUANTUM && steps <= MAX_QUANTUM,
                "Quantum must be between " + MIN_QUANTUM + " and " + MAX_QUANTUM + " steps");
        this.quantumSteps = steps;
    }

    public void setStepDelayMs(int delayMs) {
        require(delayMs >= 0 && delayMs <= 5_000, "Step delay must be between 0 and 5000 ms");
        this.stepDelayMs = delayMs;
    }

    public void setBonusEnabled(boolean enabled)          { this.bonusEnabled = enabled; }
    public void setStopAtFirstWinner(boolean stop)        { this.stopAtFirstWinner = stop; }
    public void setRandomSeed(long seed)                  { this.randomSeed = seed; }
    public void setGuiMode(boolean gui)                   { this.guiMode = gui; }
    public void setInteractive(boolean interactive)       { this.interactive = interactive; }
    public void setAutoStart(boolean autoStart)           { this.autoStart = autoStart; }

    public void setCustomBaseSpeeds(double... speeds) {
        for (double s : speeds) {
            require(s > 0, "Speeds must be positive");
        }
        this.customBaseSpeeds = speeds.clone();
    }

    // ------------------------------------------------------------ command line

    /**
     * Builds a configuration from command-line arguments.
     * Unknown or invalid options throw {@link IllegalArgumentException}.
     */
    public static RaceConfig fromArgs(String[] args) {
        RaceConfig config = new RaceConfig();
        boolean onlyConsoleFlag = args.length == 1 && "--console".equals(args[0]);

        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--console":        config.setGuiMode(false); break;
                case "--gui":            config.setGuiMode(true); break;
                case "--no-bonus":       config.setBonusEnabled(false); break;
                case "--stop-at-winner": config.setStopAtFirstWinner(true); break;
                case "--autostart":      config.setAutoStart(true); break;
                case "--cars":           config.setNumberOfCars(parseInt(option, valueAfter(args, i++))); break;
                case "--distance":       config.setFinishDistance(parseDouble(option, valueAfter(args, i++))); break;
                case "--quantum":        config.setQuantumSteps(parseInt(option, valueAfter(args, i++))); break;
                case "--delay":          config.setStepDelayMs(parseInt(option, valueAfter(args, i++))); break;
                case "--seed":           config.setRandomSeed(parseLong(option, valueAfter(args, i++))); break;
                case "--speeds":         config.setCustomBaseSpeeds(parseSpeeds(valueAfter(args, i++))); break;
                default:
                    throw new IllegalArgumentException("Unknown option: " + option);
            }
        }
        // "java -jar game.jar --console" with nothing else: ask the user interactively.
        config.setInteractive(onlyConsoleFlag);
        return config;
    }

    public static String usage() {
        return String.join(System.lineSeparator(),
                "Usage: java -jar RoundRobinRace.jar [options]",
                "  --gui                 Graphical mode (default)",
                "  --console             Console mode (alone = ask for settings interactively)",
                "  --cars N              Number of cars, " + MIN_CARS + "-" + MAX_CARS + " (default 4)",
                "  --distance D          Finish-line distance in units (default 100)",
                "  --quantum Q           Time quantum in simulation steps, "
                        + MIN_QUANTUM + "-" + MAX_QUANTUM + " (default 3)",
                "  --delay MS            Real milliseconds per simulation step (default 150)",
                "  --speeds a,b,c        Custom base speeds per car (e.g. 4,3.5,3)",
                "  --no-bonus            Disable obstacles, boosts, weather and random events",
                "  --stop-at-winner      Stop as soon as the first car finishes",
                "  --seed S              Random seed (same seed = same race)",
                "  --autostart           GUI only: start the race immediately",
                "  --help                Show this help");
    }

    /** Human-readable summary shown before the race starts. */
    public String describe() {
        return String.join(System.lineSeparator(),
                "Cars ............... " + numberOfCars,
                "Finish line ........ " + format(finishDistance) + " units",
                "Time quantum ....... " + quantumSteps + " simulation steps per turn"
                        + " (1 step = 1 move, " + stepDelayMs + " ms real time)",
                "Bonus features ..... " + (bonusEnabled ? "ON (obstacles, boost zones, weather, random events)" : "OFF"),
                "End condition ...... " + (stopAtFirstWinner
                        ? "stop immediately when the winner is found"
                        : "all cars complete the race"),
                "Random seed ........ " + randomSeed);
    }

    // --------------------------------------------------------------- helpers

    private static String valueAfter(String[] args, int index) {
        if (index + 1 >= args.length) {
            throw new IllegalArgumentException("Missing value after " + args[index]);
        }
        return args[index + 1];
    }

    private static int parseInt(String option, String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a whole number, got: " + value);
        }
    }

    private static long parseLong(String option, String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a whole number, got: " + value);
        }
    }

    private static double parseDouble(String option, String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a number, got: " + value);
        }
    }

    private static double[] parseSpeeds(String value) {
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .mapToDouble(s -> parseDouble("--speeds", s))
                .toArray();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    private static String format(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
