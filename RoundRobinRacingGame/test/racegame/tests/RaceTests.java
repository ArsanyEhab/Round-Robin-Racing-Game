package racegame.tests;

import racegame.config.RaceConfig;
import racegame.core.RaceGame;
import racegame.model.CarSnapshot;
import racegame.model.RaceResult;
import racegame.model.RaceStatus;
import racegame.model.StepOutcome;
import racegame.model.TurnRecord;
import racegame.threads.RoundRobinScheduler;
import racegame.util.Format;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Automated checks for the six test cases required by the project sheet,
 * plus a stress test with every bonus feature on.
 *
 * <p>No external library is needed: run {@code test.sh} / {@code test.bat}.
 * Every test prints the evidence it used, then PASS or FAIL.
 */
public final class RaceTests {

    private int passed = 0;
    private int failed = 0;

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.US);
        RaceTests tests = new RaceTests();
        tests.testNormalRaceFollowsCyclicOrder();
        tests.testDifferentTimeQuantum();
        tests.testFinishedCarIsSkipped();
        tests.testSimultaneousAccessIsSafe();
        tests.testRaceTermination();
        tests.testThreadCleanup();
        tests.testBonusFeaturesStress();
        tests.printSummary();
        System.exit(tests.failed == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ T1

    /** Normal race: at least three cars, turns follow the cyclic order A, B, C, A, B, C, ... */
    private void testNormalRaceFollowsCyclicOrder() throws InterruptedException {
        header("T1 Normal race - turns follow the cyclic Round-Robin order");
        RaceConfig config = baseConfig(3, 3);
        RaceResult result = new RaceGame(config).run();

        List<TurnRecord> history = result.getTurnHistory();
        StringBuilder firstTurns = new StringBuilder();
        for (int i = 0; i < Math.min(9, history.size()); i++) {
            firstTurns.append(name(history.get(i).getCarId())).append(i < 8 ? ", " : "");
        }
        System.out.println("  First 9 turns: " + firstTurns);

        boolean ok = true;
        Map<Integer, List<Integer>> byCycle = turnsPerCycle(history);
        for (Map.Entry<Integer, List<Integer>> entry : byCycle.entrySet()) {
            List<Integer> expected = new ArrayList<>();
            for (CarSnapshot car : result.getAllCars()) {
                if (car.getFinishCycle() == 0 || car.getFinishCycle() >= entry.getKey()) {
                    expected.add(car.getId());     // cars still racing in this cycle, in order
                }
            }
            if (!expected.equals(entry.getValue())) {
                ok = false;
                System.out.println("  Cycle " + entry.getKey() + " expected " + expected + " got " + entry.getValue());
            }
        }
        System.out.println("  Cycles checked: " + byCycle.size() + ", every cycle = remaining cars in order A,B,C");
        check(ok && result.getFinishingOrder().size() == 3, "turn order is cyclic in every cycle");
    }

    // ------------------------------------------------------------------ T2

    /** Different quantum: progress per turn = quantum x speed. */
    private void testDifferentTimeQuantum() throws InterruptedException {
        header("T2 Different time quantum - progress per turn changes");
        boolean ok = true;
        for (int quantum : new int[]{1, 3, 6}) {
            RaceResult result = new RaceGame(baseConfig(3, quantum)).run();
            TurnRecord firstTurnOfA = result.getTurnHistory().get(0);
            double expected = quantum * 4.0;          // Car A speed = 4.0 units/step
            System.out.println("  quantum = " + quantum + " steps -> Car A moved "
                    + Format.num(firstTurnOfA.getDistance()) + " units in its first turn (expected "
                    + Format.num(expected) + "), race took " + result.getCycles() + " cycles");
            ok &= Math.abs(firstTurnOfA.getDistance() - expected) < 1e-9;
        }
        check(ok, "distance per turn = quantum x base speed");
    }

    // ------------------------------------------------------------------ T3

    /** A car that finishes early never receives another turn. */
    private void testFinishedCarIsSkipped() throws InterruptedException {
        header("T3 Car finishes early - it is skipped in later cycles");
        RaceConfig config = baseConfig(3, 3);
        config.setCustomBaseSpeeds(12.0, 3.0, 2.5);   // Car A is much faster
        RaceResult result = new RaceGame(config).run();

        CarSnapshot carA = result.getAllCars().get(0);
        long turnsAfterFinish = result.getTurnHistory().stream()
                .filter(t -> t.getCarId() == 0 && t.getCycle() > carA.getFinishCycle())
                .count();
        System.out.println("  Car A finished in cycle " + carA.getFinishCycle()
                + "; race lasted " + result.getCycles() + " cycles");
        System.out.println("  Turns given to Car A after it finished: " + turnsAfterFinish);
        check(carA.getFinishRank() == 1 && turnsAfterFinish == 0
                && result.getCycles() > carA.getFinishCycle(), "finished car is never scheduled again");
    }

    // ------------------------------------------------------------------ T4

    /** Simultaneous access: only one car runs at a time and only the active car can move. */
    private void testSimultaneousAccessIsSafe() throws InterruptedException {
        header("T4 Simultaneous access - shared data is updated safely");

        // (a) a car that does NOT hold the turn tries to move -> rejected, nothing changes
        RaceGame idleGame = new RaceGame(baseConfig(3, 3));
        StepOutcome outcome = idleGame.getState().driveOneStep(1);
        double positionB = idleGame.getState().snapshot().getCars().get(1).getPosition();
        System.out.println("  Car B tries to move without the turn -> " + outcome + ", position stays " + positionB);
        boolean ok = outcome == StepOutcome.NOT_YOUR_TURN && positionB == 0.0;

        // (b) 30 races with 8 cars and 1 ms steps -> many real thread switches
        int maxRunning = 0;
        int rejected = 0;
        for (int run = 0; run < 30; run++) {
            RaceConfig config = baseConfig(8, 2);
            config.setStepDelayMs(1);
            config.setRandomSeed(run);
            RaceGame game = new RaceGame(config);
            RaceResult result = game.run();
            maxRunning = Math.max(maxRunning, game.getState().getMaxCarsRunningAtOnce());
            rejected += game.getState().getRejectedUpdates();
            ok &= result.getFinishingOrder().size() == 8;
            for (CarSnapshot car : result.getAllCars()) {
                ok &= Math.abs(car.getPosition() - config.getFinishDistance()) < 1e-9;
            }
        }
        System.out.println("  30 races x 8 car threads: max cars RUNNING at the same time = " + maxRunning
                + ", rejected updates = " + rejected);
        check(ok && maxRunning == 1 && rejected == 0, "mutual exclusion holds (exactly one car moves at a time)");
    }

    // ------------------------------------------------------------------ T5

    /** Race termination: stop-at-winner mode and the user's Stop request. */
    private void testRaceTermination() throws Exception {
        header("T5 Race termination - scheduling stops at the ending condition");

        RaceConfig config = baseConfig(4, 3);
        config.setStopAtFirstWinner(true);
        RaceResult result = new RaceGame(config).run();
        List<TurnRecord> history = result.getTurnHistory();
        TurnRecord lastTurn = history.get(history.size() - 1);
        CarSnapshot winner = result.getWinner();
        System.out.println("  stop-at-winner: winner = " + winner.getName() + ", last turn given to "
                + name(lastTurn.getCarId()) + ", cars finished = " + result.getFinishingOrder().size());
        boolean ok = result.getFinishingOrder().size() == 1
                && lastTurn.getCarId() == winner.getId()
                && result.isStoppedAtWinner();

        // user presses "Stop" while the race is running
        RaceConfig slow = baseConfig(4, 3);
        slow.setStepDelayMs(20);
        RaceGame game = new RaceGame(slow);
        RaceResult[] holder = new RaceResult[1];
        Thread schedulerThread = new Thread(() -> {
            try {
                holder[0] = game.run();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        schedulerThread.start();
        Thread.sleep(400);
        game.requestStop();
        schedulerThread.join(5_000);
        RaceResult stopped = holder[0];
        System.out.println("  stop request after 400 ms: race status = " + stopped.getEndStatus()
                + " after " + stopped.getCycles() + " cycle(s), cars finished = " + stopped.getFinishingOrder().size());
        ok &= stopped.getEndStatus() == RaceStatus.STOPPED && !schedulerThread.isAlive();
        check(ok, "no turns are given after the ending condition");
    }

    // ------------------------------------------------------------------ T6

    /** Thread cleanup: every car thread and the weather thread ends. */
    private void testThreadCleanup() throws InterruptedException {
        header("T6 Thread cleanup - all threads are joined");
        RaceConfig config = baseConfig(5, 3);
        config.setBonusEnabled(true);                // also starts the weather thread
        config.setStepDelayMs(2);
        config.setRandomSeed(42);
        RaceGame game = new RaceGame(config);
        RaceResult result = game.run();

        RoundRobinScheduler scheduler = game.getScheduler();
        boolean ok = result.isAllThreadsTerminated();
        for (Thread thread : scheduler.getWorkerThreads()) {
            System.out.println("  " + thread.getName() + " alive after race: " + thread.isAlive());
            ok &= !thread.isAlive();
        }
        check(ok && result.getThreadsCreated() == 6, "5 car threads + 1 weather thread all terminated");
    }

    // ------------------------------------------------------------------ bonus

    /** Every bonus feature on, many seeds: the race must always finish without deadlock. */
    private void testBonusFeaturesStress() throws InterruptedException {
        header("T7 (bonus) Obstacles, boosts, weather and random events - 40 races");
        boolean ok = true;
        int totalSkips = 0;
        long start = System.currentTimeMillis();
        for (int seed = 0; seed < 40; seed++) {
            RaceConfig config = baseConfig(6, 3);
            config.setBonusEnabled(true);
            config.setStepDelayMs(1);
            config.setRandomSeed(seed);
            RaceGame game = new RaceGame(config);
            RaceResult result = game.run();
            ok &= result.getFinishingOrder().size() == 6 && result.isAllThreadsTerminated();
            ok &= game.getState().getMaxCarsRunningAtOnce() == 1;
            // blocked cars get fewer turns than cycles
            for (CarSnapshot car : result.getAllCars()) {
                totalSkips += car.getFinishCycle() - car.getTurnsTaken();
            }
        }
        System.out.println("  40 races finished in " + (System.currentTimeMillis() - start)
                + " ms, turns lost to rocks/breakdowns: " + totalSkips);
        check(ok && totalSkips > 0, "bonus races always finish; blocked cars lose turns");
    }

    // ------------------------------------------------------------------ helpers

    private static RaceConfig baseConfig(int cars, int quantum) {
        RaceConfig config = new RaceConfig();
        config.setGuiMode(false);
        config.setNumberOfCars(cars);
        config.setQuantumSteps(quantum);
        config.setFinishDistance(100);
        config.setStepDelayMs(0);
        config.setBonusEnabled(false);   // deterministic movement for exact checks
        config.setRandomSeed(1);
        return config;
    }

    private static Map<Integer, List<Integer>> turnsPerCycle(List<TurnRecord> history) {
        Map<Integer, List<Integer>> byCycle = new TreeMap<>();
        for (TurnRecord turn : history) {
            byCycle.computeIfAbsent(turn.getCycle(), c -> new ArrayList<>()).add(turn.getCarId());
        }
        return byCycle;
    }

    private static String name(int carId) {
        return "Car " + (char) ('A' + carId);
    }

    private static void header(String title) {
        System.out.println();
        System.out.println(title);
    }

    private void check(boolean condition, String description) {
        if (condition) {
            passed++;
            System.out.println("  PASS - " + description);
        } else {
            failed++;
            System.out.println("  FAIL - " + description);
        }
    }

    private void printSummary() {
        System.out.println();
        System.out.println("=========================================");
        System.out.println(" Tests passed: " + passed + " / " + (passed + failed));
        System.out.println("=========================================");
    }
}
