package racegame.model;

import java.util.Collections;
import java.util.List;

/** The final outcome of a race, produced by the scheduler after all threads are joined. */
public final class RaceResult {

    private final RaceStatus endStatus;
    private final boolean stoppedAtWinner;
    private final int cycles;
    private final List<CarSnapshot> finishingOrder;
    private final List<CarSnapshot> allCars;
    private final List<TurnRecord> turnHistory;
    private final int threadsCreated;
    private final boolean allThreadsTerminated;

    public RaceResult(RaceStatus endStatus, boolean stoppedAtWinner, int cycles,
                      List<CarSnapshot> finishingOrder, List<CarSnapshot> allCars,
                      List<TurnRecord> turnHistory, int threadsCreated, boolean allThreadsTerminated) {
        this.endStatus = endStatus;
        this.stoppedAtWinner = stoppedAtWinner;
        this.cycles = cycles;
        this.finishingOrder = Collections.unmodifiableList(finishingOrder);
        this.allCars = Collections.unmodifiableList(allCars);
        this.turnHistory = Collections.unmodifiableList(turnHistory);
        this.threadsCreated = threadsCreated;
        this.allThreadsTerminated = allThreadsTerminated;
    }

    public RaceStatus getEndStatus()             { return endStatus; }
    public boolean isStoppedAtWinner()           { return stoppedAtWinner; }
    public int getCycles()                       { return cycles; }
    public List<CarSnapshot> getFinishingOrder() { return finishingOrder; }
    public List<CarSnapshot> getAllCars()        { return allCars; }
    public List<TurnRecord> getTurnHistory()     { return turnHistory; }
    public int getThreadsCreated()               { return threadsCreated; }
    public boolean isAllThreadsTerminated()      { return allThreadsTerminated; }

    /** The winner, or null if nobody finished (e.g. stopped by the user). */
    public CarSnapshot getWinner() {
        return finishingOrder.isEmpty() ? null : finishingOrder.get(0);
    }
}
