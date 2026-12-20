package racegame.ui.console;

import racegame.config.RaceConfig;

import java.util.Scanner;
import java.util.function.Consumer;

/** Asks the user for the race settings in the terminal (used by "--console" with no other options). */
public final class ConsoleSetup {

    private final Scanner in = new Scanner(System.in);

    public void askUser(RaceConfig config) {
        System.out.println("=== Round-Robin Racing Game - setup (press Enter to keep the default) ===");
        askInt("Number of cars (" + RaceConfig.MIN_CARS + "-" + RaceConfig.MAX_CARS + ")",
                config.getNumberOfCars(), config::setNumberOfCars);
        askInt("Finish-line distance (units)", (int) config.getFinishDistance(), config::setFinishDistance);
        askInt("Time quantum (simulation steps per turn)", config.getQuantumSteps(), config::setQuantumSteps);
        askInt("Real milliseconds per step", config.getStepDelayMs(), config::setStepDelayMs);
        config.setBonusEnabled(askYesNo("Enable bonus features (obstacles, boosts, weather)?", config.isBonusEnabled()));
        config.setStopAtFirstWinner(askYesNo("Stop the race as soon as the winner finishes?", config.isStopAtFirstWinner()));
        System.out.println();
    }

    private void askInt(String question, int defaultValue, Consumer<Integer> setter) {
        while (true) {
            System.out.print(question + " [" + defaultValue + "]: ");
            String line = in.hasNextLine() ? in.nextLine().trim() : "";
            if (line.isEmpty()) {
                return;
            }
            try {
                setter.accept(Integer.parseInt(line));
                return;
            } catch (NumberFormatException e) {
                System.out.println("  Please type a whole number.");
            } catch (IllegalArgumentException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }

    private boolean askYesNo(String question, boolean defaultValue) {
        System.out.print(question + " (y/n) [" + (defaultValue ? "y" : "n") + "]: ");
        String line = in.hasNextLine() ? in.nextLine().trim().toLowerCase() : "";
        if (line.isEmpty()) {
            return defaultValue;
        }
        return line.startsWith("y");
    }
}
