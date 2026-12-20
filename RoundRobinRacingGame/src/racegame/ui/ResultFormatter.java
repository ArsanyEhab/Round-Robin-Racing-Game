package racegame.ui;

import racegame.model.CarSnapshot;
import racegame.model.RaceResult;
import racegame.model.RaceStatus;
import racegame.util.Format;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Turns a {@link RaceResult} into the final results table (shared by console and GUI). */
public final class ResultFormatter {

    private ResultFormatter() { }

    public static String format(RaceResult result) {
        String nl = System.lineSeparator();
        StringBuilder sb = new StringBuilder();
        sb.append("======================= RACE RESULTS =======================").append(nl);

        CarSnapshot winner = result.getWinner();
        sb.append("Winner: ").append(winner == null ? "none" : winner.getName()).append(nl);
        if (result.getEndStatus() == RaceStatus.STOPPED) {
            sb.append("(Race was stopped by the user)").append(nl);
        } else if (result.isStoppedAtWinner()) {
            sb.append("(Simulation stopped immediately after the winner was found)").append(nl);
        }
        sb.append(nl);
        sb.append(String.format("%-6s %-8s %-15s %-12s %-6s%n", "Place", "Car", "Final position", "Finish cycle", "Turns"));
        sb.append("------------------------------------------------------------").append(nl);

        for (CarSnapshot car : rankedCars(result)) {
            String place = car.isFinished() ? Format.ordinal(car.getFinishRank()) : "DNF";
            String cycle = car.isFinished() ? String.valueOf(car.getFinishCycle()) : "-";
            sb.append(String.format("%-6s %-8s %-15s %-12s %-6d%n",
                    place, car.getName(), Format.num(car.getPosition()), cycle, car.getTurnsTaken()));
        }
        sb.append("------------------------------------------------------------").append(nl);
        sb.append("Round-Robin cycles: ").append(result.getCycles())
          .append("   |   Turns given: ").append(result.getTurnHistory().size()).append(nl);
        sb.append("Thread cleanup: ").append(result.getThreadsCreated()).append(" worker thread(s) joined - ")
          .append(result.isAllThreadsTerminated() ? "ALL TERMINATED SAFELY" : "WARNING: some threads still alive")
          .append(nl);
        sb.append("============================================================");
        return sb.toString();
    }

    /** Finished cars in finishing order, then unfinished cars by position. */
    public static List<CarSnapshot> rankedCars(RaceResult result) {
        List<CarSnapshot> ranked = new ArrayList<>(result.getFinishingOrder());
        List<CarSnapshot> others = new ArrayList<>();
        for (CarSnapshot car : result.getAllCars()) {
            if (!car.isFinished()) {
                others.add(car);
            }
        }
        others.sort(Comparator.comparingDouble(CarSnapshot::getPosition).reversed());
        ranked.addAll(others);
        return ranked;
    }
}
