package racegame;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static racegame.RaceState.fmt;

/** Automated checks for the six test cases of the project sheet, plus a bonus stress test. */
public final class RaceTests {
    private static int passed, failed;

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.US);
        normalRaceFollowsCyclicOrder();
        differentQuantum();
        finishedCarIsSkipped();
        simultaneousAccessIsSafe();
        raceTermination();
        threadCleanup();
        bonusStress();
        System.out.println("\n=========================================");
        System.out.println(" Tests passed: " + passed + " / " + (passed + failed));
        System.out.println("=========================================");
        System.exit(failed == 0 ? 0 : 1);
    }

    /** T1: at least three cars; every cycle gives turns to the remaining cars in order A, B, C. */
    static void normalRaceFollowsCyclicOrder() throws InterruptedException {
        header("T1 Normal race - turns follow the cyclic Round-Robin order");
        Scheduler.Result r = new Scheduler(config(3, 3)).run();
        System.out.println("  First 9 turns: " + r.history().stream().limit(9)
                .map(t -> name(t.carId())).collect(Collectors.joining(", ")));
        Map<Integer, List<Integer>> byCycle = new TreeMap<>();
        r.history().forEach(t -> byCycle.computeIfAbsent(t.cycle(), c -> new java.util.ArrayList<>()).add(t.carId()));
        boolean ok = r.finalState().finishOrder().size() == 3;
        for (var entry : byCycle.entrySet()) {
            List<Integer> stillRacing = r.finalState().cars().stream()
                    .filter(c -> c.finishCycle() >= entry.getKey()).map(Snapshot.CarView::id).toList();
            ok &= stillRacing.equals(entry.getValue());
        }
        System.out.println("  Cycles checked: " + byCycle.size() + ", every cycle = remaining cars in order A,B,C");
        check(ok, "turn order is cyclic in every cycle");
    }

    /** T2: distance moved in one turn = quantum x speed. */
    static void differentQuantum() throws InterruptedException {
        header("T2 Different time quantum - progress per turn changes");
        boolean ok = true;
        for (int q : new int[]{1, 3, 6}) {
            Scheduler.Result r = new Scheduler(config(3, q)).run();
            double moved = r.history().get(0).distance();   // first turn of Car A (speed 4.0)
            System.out.println("  quantum = " + q + " steps -> Car A moved " + fmt(moved) + " units in its first turn"
                    + " (expected " + fmt(q * 4.0) + "), race took " + r.finalState().cycle() + " cycles");
            ok &= Math.abs(moved - q * 4.0) < 1e-9;
        }
        check(ok, "distance per turn = quantum x base speed");
    }

    /** T3: a car that finishes early never gets another turn. */
    static void finishedCarIsSkipped() throws InterruptedException {
        header("T3 Car finishes early - it is skipped in later cycles");
        Config c = config(3, 3);
        c.speeds = new double[]{12.0, 3.0, 2.5};
        Scheduler.Result r = new Scheduler(c).run();
        Snapshot.CarView a = r.finalState().cars().get(0);
        long later = r.history().stream().filter(t -> t.carId() == 0 && t.cycle() > a.finishCycle()).count();
        System.out.println("  Car A finished in cycle " + a.finishCycle() + "; race lasted " + r.finalState().cycle() + " cycles");
        System.out.println("  Turns given to Car A after it finished: " + later);
        check(a.rank() == 1 && later == 0 && r.finalState().cycle() > a.finishCycle(), "finished car is never scheduled again");
    }

    /** T4: only the car holding the turn can move, and only one car runs at a time. */
    static void simultaneousAccessIsSafe() throws InterruptedException {
        header("T4 Simultaneous access - shared data is updated safely");
        RaceState idle = new Scheduler(config(3, 3)).state();
        boolean moved = idle.driveOneStep(1);
        double posB = idle.snapshot().cars().get(1).position();
        System.out.println("  Car B tries to move without the turn -> " + (moved ? "MOVED" : "REJECTED")
                + ", position stays " + posB);
        boolean ok = !moved && posB == 0;

        int maxRunning = 0, rejected = 0;
        for (int seed = 0; seed < 30; seed++) {
            Config c = config(8, 2);
            c.delayMs = 1;
            c.seed = seed;
            Scheduler s = new Scheduler(c);
            Scheduler.Result r = s.run();
            maxRunning = Math.max(maxRunning, s.state().maxCarsRunningAtOnce());
            rejected += s.state().rejectedMoves();
            ok &= r.finalState().cars().stream().allMatch(car -> car.position() == c.distance);
        }
        System.out.println("  30 races x 8 car threads: max cars RUNNING at the same time = " + maxRunning
                + ", rejected updates = " + rejected);
        check(ok && maxRunning == 1 && rejected == 0, "mutual exclusion holds (exactly one car moves at a time)");
    }

    /** T5: no turns after the ending condition (stop-at-winner, and the Stop request). */
    static void raceTermination() throws Exception {
        header("T5 Race termination - scheduling stops at the ending condition");
        Config c = config(4, 3);
        c.stopAtWinner = true;
        Scheduler.Result r = new Scheduler(c).run();
        RaceState.Turn last = r.history().get(r.history().size() - 1);
        int winner = r.finalState().finishOrder().get(0);
        System.out.println("  stop-at-winner: winner = " + name(winner) + ", last turn given to " + name(last.carId())
                + ", cars finished = " + r.finalState().finishOrder().size());
        boolean ok = r.finalState().finishOrder().size() == 1 && last.carId() == winner;

        Config slow = config(4, 3);
        slow.delayMs = 20;
        Scheduler s = new Scheduler(slow);
        Scheduler.Result[] result = new Scheduler.Result[1];
        Thread runner = new Thread(() -> {
            try { result[0] = s.run(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        runner.start();
        Thread.sleep(400);
        s.requestStop();
        runner.join(5_000);
        System.out.println("  stop request after 400 ms: race status = " + result[0].finalState().phase()
                + " after " + result[0].finalState().cycle() + " cycle(s)");
        check(ok && result[0].finalState().phase() == RaceState.Phase.STOPPED && !runner.isAlive(),
                "no turns are given after the ending condition");
    }

    /** T6: every car thread and the weather thread have ended after the race. */
    static void threadCleanup() throws InterruptedException {
        header("T6 Thread cleanup - all threads are joined");
        Config c = config(5, 3);
        c.bonus = true;
        c.delayMs = 2;
        c.seed = 42;
        Scheduler s = new Scheduler(c);
        Scheduler.Result r = s.run();
        boolean ok = r.allJoined() && r.threads() == 6;
        for (Thread t : s.threads()) {
            System.out.println("  " + t.getName() + " alive after race: " + t.isAlive());
            ok &= !t.isAlive();
        }
        check(ok, "5 car threads + 1 weather thread all terminated");
    }

    /** T7 (bonus): every bonus feature on, many seeds; races always finish, blocked cars lose turns. */
    static void bonusStress() throws InterruptedException {
        header("T7 (bonus) Obstacles, boosts, weather and random events - 40 races");
        boolean ok = true;
        int lostTurns = 0;
        long start = System.currentTimeMillis();
        for (int seed = 0; seed < 40; seed++) {
            Config c = config(6, 3);
            c.bonus = true;
            c.delayMs = 1;
            c.seed = seed;
            Scheduler s = new Scheduler(c);
            Scheduler.Result r = s.run();
            ok &= r.finalState().finishOrder().size() == 6 && r.allJoined() && s.state().maxCarsRunningAtOnce() == 1;
            lostTurns += r.finalState().cars().stream().mapToInt(car -> car.finishCycle() - car.turns()).sum();
        }
        System.out.println("  40 races finished in " + (System.currentTimeMillis() - start)
                + " ms, turns lost to rocks/breakdowns: " + lostTurns);
        check(ok && lostTurns > 0, "bonus races always finish; blocked cars lose turns");
    }

    // ---------------------------------------------------------------- helpers

    /** Bonus off and no delay: movement is deterministic, so exact values can be checked. */
    static Config config(int cars, int quantum) {
        Config c = new Config();
        c.gui = false;
        c.cars = cars;
        c.quantum = quantum;
        c.delayMs = 0;
        c.bonus = false;
        c.seed = 1;
        return c.validate();
    }

    static String name(int id) { return "Car " + (char) ('A' + id); }

    static void header(String title) { System.out.println("\n" + title); }

    static void check(boolean ok, String description) {
        if (ok) passed++; else failed++;
        System.out.println("  " + (ok ? "PASS" : "FAIL") + " - " + description);
    }
}
