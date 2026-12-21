package racegame;

import java.util.ArrayList;
import java.util.List;

/**
 * The Round-Robin scheduler. {@link #run()} executes on the calling thread,
 * which in this program is always the MAIN thread.
 */
final class Scheduler {
    record Result(Snapshot finalState, List<RaceState.Turn> history, int threads, boolean allJoined) {}

    private final RaceState state;
    private final List<Thread> threads = new ArrayList<>();

    Scheduler(Config config) {
        this.state = new RaceState(config);
    }

    RaceState state()     { return state; }
    List<Thread> threads() { return List.copyOf(threads); }
    void requestStop()    { state.requestStop(); }

    Result run() throws InterruptedException {
        for (int id = 0; id < state.carCount(); id++) threads.add(new CarThread(id, state));
        if (state.config.bonus) threads.add(new WeatherThread(state));
        threads.forEach(Thread::start);
        state.start();                                    // prints the initial configuration

        int cycle = 0;
        while (!state.shouldEnd()) {
            state.beginCycle(++cycle);
            for (int id = 0; id < state.carCount(); id++) {   // fixed cyclic order A, B, C, ...
                if (state.shouldEnd()) break;             // e.g. winner in stop-at-winner mode
                if (state.isFinished(id)) continue;       // finished cars never run again
                if (state.skipIfBlocked(id)) continue;    // blocked car loses this turn
                state.runTurn(id);                        // signal the car, wait until it yields
            }
        }
        state.end();                                      // raceOver = true, wake every thread

        boolean allJoined = true;
        for (Thread t : threads) {
            t.join(5_000);
            if (t.isAlive()) { t.interrupt(); t.join(5_000); }   // last resort, never needed
            allJoined &= !t.isAlive();
        }
        return new Result(state.snapshot(), state.history(), threads.size(), allJoined);
    }
}
