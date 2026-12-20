package racegame;

import racegame.config.RaceConfig;
import racegame.core.RaceGame;
import racegame.model.RaceResult;
import racegame.ui.console.ConsoleSetup;
import racegame.ui.console.ConsoleView;
import racegame.ui.gui.RaceWindow;

import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.Locale;

/**
 * Entry point. In both modes the MAIN thread is the Round-Robin scheduler:
 * {@link RaceGame#run()} executes the scheduler loop on the calling thread.
 */
public final class Main {

    private Main() { }

    public static void main(String[] args) {
        Locale.setDefault(Locale.US);   // same number format on every computer

        if (Arrays.asList(args).contains("--help")) {
            System.out.println(RaceConfig.usage());
            return;
        }
        RaceConfig config;
        try {
            config = RaceConfig.fromArgs(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.err.println(RaceConfig.usage());
            System.exit(1);
            return;
        }
        if (config.isGuiMode() && GraphicsEnvironment.isHeadless()) {
            System.out.println("No display available - switching to console mode.");
            config.setGuiMode(false);
        }

        try {
            if (config.isGuiMode()) {
                runWithGui(config);
            } else {
                runInConsole(config);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Interrupted - exiting.");
        }
    }

    private static void runInConsole(RaceConfig config) throws InterruptedException {
        if (config.isInteractive()) {
            new ConsoleSetup().askUser(config);
        }
        ConsoleView console = new ConsoleView();
        RaceGame game = new RaceGame(config);
        game.addListener(console);

        RaceResult result = game.run();          // the main thread is the scheduler
        console.printResults(result);
    }

    private static void runWithGui(RaceConfig defaults) throws InterruptedException {
        RaceWindow window = RaceWindow.open(defaults);
        while (true) {
            RaceConfig config = window.waitForStartRequest();   // main thread sleeps until "Start"
            ConsoleView console = new ConsoleView();             // console log = evidence for the report
            RaceGame game = new RaceGame(config);
            game.addListener(console);
            game.addListener(window);
            window.attachGame(game);

            RaceResult result = game.run();      // the main thread is the scheduler
            console.printResults(result);
            window.showResults(result);
        }
    }
}
