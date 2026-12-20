package racegame.model;

/**
 * One racing car (plain data).
 *
 * <p><b>Thread-safety:</b> a Car is shared data. It is changed by its own
 * CarThread and by the scheduler, and read by the views. Every method of this
 * class must therefore only be called while holding the lock of
 * {@code RaceState}. Views never read a Car directly; they get an immutable
 * {@link CarSnapshot} instead.
 */
public final class Car {

    private final int id;
    private final String name;
    private final double baseSpeed;

    private double position = 0.0;
    private CarStatus status = CarStatus.WAITING;
    private int turnsTaken = 0;
    private int finishRank = 0;      // 0 = not finished yet
    private int finishCycle = 0;

    // Temporary effects (bonus features)
    private int slowStepsLeft = 0;   // oil spill
    private int boostStepsLeft = 0;  // nitro boost
    private int turnsToSkip = 0;     // rock / breakdown
    private String blockReason = "";
    private Weather lastSeenWeather = Weather.CLEAR;

    public Car(int id, String name, double baseSpeed) {
        this.id = id;
        this.name = name;
        this.baseSpeed = baseSpeed;
    }

    public int getId()             { return id; }
    public String getName()        { return name; }
    public double getBaseSpeed()   { return baseSpeed; }
    public double getPosition()    { return position; }
    public CarStatus getStatus()   { return status; }
    public int getTurnsTaken()     { return turnsTaken; }
    public int getFinishRank()     { return finishRank; }
    public int getFinishCycle()    { return finishCycle; }
    public int getSlowStepsLeft()  { return slowStepsLeft; }
    public int getBoostStepsLeft() { return boostStepsLeft; }
    public int getTurnsToSkip()    { return turnsToSkip; }
    public String getBlockReason() { return blockReason; }
    public Weather getLastSeenWeather() { return lastSeenWeather; }

    public boolean isFinished()    { return status == CarStatus.FINISHED; }

    public void moveTo(double newPosition)       { this.position = newPosition; }
    public void setStatus(CarStatus status)      { this.status = status; }
    public void countTurn()                      { this.turnsTaken++; }
    public void setLastSeenWeather(Weather w)    { this.lastSeenWeather = w; }

    public void markFinished(int rank, int cycle) {
        this.status = CarStatus.FINISHED;
        this.finishRank = rank;
        this.finishCycle = cycle;
        this.turnsToSkip = 0;
        this.slowStepsLeft = 0;
        this.boostStepsLeft = 0;
    }

    public void applySlowdown(int steps) { this.slowStepsLeft = steps; }
    public void applyBoost(int steps)    { this.boostStepsLeft = steps; }

    public void block(int turns, String reason) {
        this.turnsToSkip = turns;
        this.blockReason = reason;
    }

    /** Uses up one skipped turn. Returns true while the car is still blocked afterwards. */
    public boolean useSkippedTurn() {
        if (turnsToSkip > 0) {
            turnsToSkip--;
        }
        return turnsToSkip > 0;
    }

    /** Called after every movement step: temporary effects last a limited number of steps. */
    public void consumeEffectStep() {
        if (slowStepsLeft > 0)  slowStepsLeft--;
        if (boostStepsLeft > 0) boostStepsLeft--;
    }

    public CarSnapshot snapshot() {
        return new CarSnapshot(id, name, baseSpeed, position, status, turnsTaken,
                finishRank, finishCycle, slowStepsLeft > 0, boostStepsLeft > 0, turnsToSkip, blockReason);
    }
}
