package racegame;

import java.awt.GraphicsEnvironment;
import java.util.List;
import java.util.Locale;

/** Entry point. In both modes the MAIN thread runs the Round-Robin scheduler. */
public final class Main {

    public static void main(String[] args) throws InterruptedException {
        Locale.setDefault(Locale.US);                    // "12.5", never "12,5"
        if (List.of(args).contains("--help")) {
            System.out.println(Config.USAGE);
            return;
        }
        Config config;
        try {
            config = Config.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage() + "\n" + Config.USAGE);
            System.exit(1);
            return;
        }
        if (config.gui && GraphicsEnvironment.isHeadless()) {
            System.out.println("No display available - switching to console mode.");
            config.gui = false;
        }

        if (!config.gui) {
            if (config.ask) ConsoleView.ask(config);
            Scheduler scheduler = new Scheduler(config);
            scheduler.state().addListener(new ConsoleView());
            System.out.println(ConsoleView.results(scheduler.run()));   // main thread = scheduler
            return;
        }

        RaceWindow window = RaceWindow.open(config);
        while (true) {
            Scheduler scheduler = new Scheduler(window.waitForStart());  // sleeps until "Start" is pressed
            scheduler.state().addListener(new ConsoleView());
            scheduler.state().addListener(window);
            window.attach(scheduler);
            Scheduler.Result result = scheduler.run();                  // main thread = scheduler
            System.out.println(ConsoleView.results(result));
            window.showResults(result);
        }
    }
}
