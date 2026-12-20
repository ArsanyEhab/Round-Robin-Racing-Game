package racegame.model;

/** One entry of the scheduling history: which car ran in which cycle and how far it moved. */
public final class TurnRecord {

    private final int cycle;
    private final int carId;
    private final double startPosition;
    private final double endPosition;

    public TurnRecord(int cycle, int carId, double startPosition, double endPosition) {
        this.cycle = cycle;
        this.carId = carId;
        this.startPosition = startPosition;
        this.endPosition = endPosition;
    }

    public int getCycle()            { return cycle; }
    public int getCarId()            { return carId; }
    public double getStartPosition() { return startPosition; }
    public double getEndPosition()   { return endPosition; }
    public double getDistance()      { return endPosition - startPosition; }
}
