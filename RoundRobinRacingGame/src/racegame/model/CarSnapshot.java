package racegame.model;

/**
 * An immutable copy of a car's state at one moment. Views (console / GUI)
 * use snapshots so they never touch shared data without the lock.
 */
public final class CarSnapshot {

    private final int id;
    private final String name;
    private final double baseSpeed;
    private final double position;
    private final CarStatus status;
    private final int turnsTaken;
    private final int finishRank;
    private final int finishCycle;
    private final boolean slowed;
    private final boolean boosted;
    private final int turnsToSkip;
    private final String blockReason;

    public CarSnapshot(int id, String name, double baseSpeed, double position, CarStatus status,
                       int turnsTaken, int finishRank, int finishCycle, boolean slowed,
                       boolean boosted, int turnsToSkip, String blockReason) {
        this.id = id;
        this.name = name;
        this.baseSpeed = baseSpeed;
        this.position = position;
        this.status = status;
        this.turnsTaken = turnsTaken;
        this.finishRank = finishRank;
        this.finishCycle = finishCycle;
        this.slowed = slowed;
        this.boosted = boosted;
        this.turnsToSkip = turnsToSkip;
        this.blockReason = blockReason;
    }

    public int getId()             { return id; }
    public String getName()        { return name; }
    public double getBaseSpeed()   { return baseSpeed; }
    public double getPosition()    { return position; }
    public CarStatus getStatus()   { return status; }
    public int getTurnsTaken()     { return turnsTaken; }
    public int getFinishRank()     { return finishRank; }
    public int getFinishCycle()    { return finishCycle; }
    public boolean isSlowed()      { return slowed; }
    public boolean isBoosted()     { return boosted; }
    public int getTurnsToSkip()    { return turnsToSkip; }
    public String getBlockReason() { return blockReason; }
    public boolean isFinished()    { return status == CarStatus.FINISHED; }

    /** Short text describing active effects, e.g. "NITRO" or "SLOWED". Empty if none. */
    public String effectsLabel() {
        StringBuilder sb = new StringBuilder();
        if (boosted) sb.append("NITRO ");
        if (slowed)  sb.append("SLOWED ");
        if (turnsToSkip > 0) sb.append("SKIP x").append(turnsToSkip).append(' ');
        return sb.toString().trim();
    }
}
