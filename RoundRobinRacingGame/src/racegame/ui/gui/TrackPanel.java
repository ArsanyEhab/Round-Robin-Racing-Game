package racegame.ui.gui;

import racegame.model.BoostZone;
import racegame.model.CarSnapshot;
import racegame.model.CarStatus;
import racegame.model.Obstacle;
import racegame.model.ObstacleType;
import racegame.model.RaceSnapshot;
import racegame.model.RaceStatus;
import racegame.model.Track;
import racegame.model.Weather;
import racegame.util.Format;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Stroke;

/**
 * Draws the race track: one lane per car, boost zones, obstacles, the cars
 * and a weather overlay. It only paints the latest {@link RaceSnapshot}; it
 * never reads shared race data directly.
 */
final class TrackPanel extends JPanel {

    private static final int LABEL_WIDTH = 150;
    private static final int RIGHT_MARGIN = 80;
    private static final int TOP_MARGIN = 34;
    private static final int BOTTOM_MARGIN = 14;
    private static final int CAR_LENGTH = 54;
    private static final int CAR_HEIGHT = 24;

    private static final Color ASPHALT = new Color(0x37474F);
    private static final Color LANE_LINE = new Color(255, 255, 255, 140);
    private static final Color BOOST_FILL = new Color(76, 175, 80, 90);
    private static final Color HIGHLIGHT = new Color(0xFFD600);

    private RaceSnapshot snapshot;
    private int frame = 0;   // used to animate the rain

    TrackPanel() {
        setPreferredSize(new Dimension(900, 420));
        setBackground(new Color(0x263238));
    }

    /** Must be called on the Swing event thread. */
    void update(RaceSnapshot newSnapshot) {
        this.snapshot = newSnapshot;
        frame++;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        try {
            if (snapshot == null) {
                drawCenteredText(g, "Choose the settings above and press  Start Race", getHeight() / 2);
                return;
            }
            int laneCount = snapshot.getCars().size();
            int laneHeight = Math.max(CAR_HEIGHT + 10, (getHeight() - TOP_MARGIN - BOTTOM_MARGIN) / laneCount);

            drawAsphalt(g, laneCount, laneHeight);
            drawRuler(g);
            drawBoostZones(g, laneCount, laneHeight);
            drawStartAndFinish(g, laneCount, laneHeight);
            drawObstacles(g, laneHeight);
            for (CarSnapshot car : snapshot.getCars()) {
                drawLaneLabel(g, car, laneHeight);
                drawCar(g, car, laneHeight);
            }
            drawWeather(g, laneCount, laneHeight);
            drawWinnerBanner(g);
        } finally {
            g.dispose();
        }
    }

    // ------------------------------------------------------------ geometry

    private int trackLeft()  { return LABEL_WIDTH; }
    private int trackRight() { return getWidth() - RIGHT_MARGIN; }

    /** x of the car's rear for a given position (front touches the finish at the end). */
    private int xFor(double position) {
        double finish = snapshot.getTrack().getFinishDistance();
        int usable = trackRight() - trackLeft() - CAR_LENGTH;
        return trackLeft() + (int) Math.round(position / finish * usable);
    }

    /** x of a track point (obstacles, zones). */
    private int pointX(double position) {
        return xFor(position) + CAR_LENGTH;
    }

    private int laneTop(int lane, int laneHeight) {
        return TOP_MARGIN + lane * laneHeight;
    }

    // ------------------------------------------------------------ drawing

    private void drawAsphalt(Graphics2D g, int laneCount, int laneHeight) {
        g.setColor(ASPHALT);
        g.fillRect(trackLeft(), TOP_MARGIN, trackRight() - trackLeft(), laneCount * laneHeight);

        Stroke old = g.getStroke();
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{14f, 10f}, 0f));
        g.setColor(LANE_LINE);
        for (int lane = 1; lane < laneCount; lane++) {
            int y = laneTop(lane, laneHeight);
            g.drawLine(trackLeft(), y, trackRight(), y);
        }
        g.setStroke(old);
    }

    private void drawRuler(Graphics2D g) {
        double finish = snapshot.getTrack().getFinishDistance();
        g.setFont(getFont().deriveFont(11f));
        g.setColor(new Color(0xB0BEC5));
        for (int i = 0; i <= 10; i++) {
            double position = finish * i / 10.0;
            int x = pointX(position);
            g.drawLine(x, TOP_MARGIN - 6, x, TOP_MARGIN);
            String label = Format.num(position).replace(".0", "");
            g.drawString(label, x - g.getFontMetrics().stringWidth(label) / 2, TOP_MARGIN - 9);
        }
    }

    private void drawBoostZones(Graphics2D g, int laneCount, int laneHeight) {
        g.setFont(getFont().deriveFont(Font.BOLD, 10f));
        for (BoostZone zone : snapshot.getTrack().getBoostZones()) {
            int x1 = pointX(zone.getStart());
            int x2 = pointX(zone.getEnd());
            g.setColor(BOOST_FILL);
            g.fillRect(x1, TOP_MARGIN, x2 - x1, laneCount * laneHeight);
            g.setColor(new Color(0xA5D6A7));
            for (int lane = 0; lane < laneCount; lane++) {
                int cy = laneTop(lane, laneHeight) + laneHeight / 2;
                drawChevron(g, (x1 + x2) / 2 - 6, cy);
                drawChevron(g, (x1 + x2) / 2 + 2, cy);
            }
            g.drawString("BOOST x" + zone.getMultiplier(), x1 + 2, TOP_MARGIN + laneCount * laneHeight + 12);
        }
    }

    private void drawChevron(Graphics2D g, int x, int cy) {
        g.drawLine(x, cy - 5, x + 5, cy);
        g.drawLine(x + 5, cy, x, cy + 5);
    }

    private void drawStartAndFinish(Graphics2D g, int laneCount, int laneHeight) {
        int height = laneCount * laneHeight;
        g.setColor(Color.WHITE);
        g.fillRect(pointX(0) - 2, TOP_MARGIN, 3, height);

        int x = trackRight() - 12;
        int square = 6;
        for (int row = 0; row * square < height; row++) {
            for (int col = 0; col < 2; col++) {
                g.setColor((row + col) % 2 == 0 ? Color.WHITE : Color.BLACK);
                g.fillRect(x + col * square, TOP_MARGIN + row * square, square,
                        Math.min(square, height - row * square));
            }
        }
    }

    private void drawObstacles(Graphics2D g, int laneHeight) {
        for (Obstacle obstacle : snapshot.getTrack().getObstacles()) {
            int x = pointX(obstacle.getPosition());
            int cy = laneTop(obstacle.getLane(), laneHeight) + laneHeight / 2;
            if (obstacle.getType() == ObstacleType.OIL_SPILL) {
                g.setColor(new Color(10, 10, 10, 230));
                g.fillOval(x - 11, cy - 7, 22, 14);
                g.setColor(new Color(150, 110, 230, 200));
                g.drawOval(x - 11, cy - 7, 22, 14);
                g.drawArc(x - 6, cy - 4, 8, 6, 20, 140);
            } else {
                Polygon rock = new Polygon(
                        new int[]{x - 10, x - 4, x + 5, x + 10, x + 3},
                        new int[]{cy + 7, cy - 7, cy - 8, cy + 7, cy + 9}, 5);
                g.setColor(new Color(0xA1887F));
                g.fillPolygon(rock);
                g.setColor(new Color(0x5D4037));
                g.drawPolygon(rock);
            }
        }
    }

    private void drawLaneLabel(Graphics2D g, CarSnapshot car, int laneHeight) {
        int top = laneTop(car.getId(), laneHeight);
        int cy = top + laneHeight / 2;
        boolean current = car.getId() == snapshot.getCurrentCarId();

        if (current) {
            g.setColor(new Color(255, 214, 0, 50));
            g.fillRect(0, top, LABEL_WIDTH, laneHeight);
            g.setColor(HIGHLIGHT);
            g.fillPolygon(new int[]{6, 16, 6}, new int[]{cy - 7, cy, cy + 7}, 3);
        }
        g.setColor(CarColors.forCar(car.getId()));
        g.fillRoundRect(22, cy - 7, 14, 14, 4, 4);

        g.setColor(Color.WHITE);
        g.setFont(getFont().deriveFont(Font.BOLD, 13f));
        g.drawString(car.getName(), 42, cy - 2);
        g.setFont(getFont().deriveFont(11f));
        g.setColor(statusColor(car.getStatus()));
        g.drawString(car.getStatus().toString(), 42, cy + 12);

        g.setColor(Color.WHITE);
        g.setFont(getFont().deriveFont(Font.BOLD, 13f));
        g.drawString(Format.num(car.getPosition()), trackRight() + 8, cy + 5);
    }

    private void drawCar(Graphics2D g, CarSnapshot car, int laneHeight) {
        int x = xFor(car.getPosition());
        int y = laneTop(car.getId(), laneHeight) + (laneHeight - CAR_HEIGHT) / 2;
        boolean current = car.getId() == snapshot.getCurrentCarId();

        if (current) {                                  // glow around the active car
            g.setColor(new Color(255, 214, 0, 120));
            g.fillRoundRect(x - 5, y - 5, CAR_LENGTH + 10, CAR_HEIGHT + 10, 16, 16);
        }
        if (car.isBoosted()) {                          // nitro flame
            g.setColor(new Color(0xFF6D00));
            g.fillPolygon(new int[]{x, x - 16, x}, new int[]{y + 5, y + CAR_HEIGHT / 2, y + CAR_HEIGHT - 5}, 3);
        }

        g.setColor(Color.BLACK);                         // wheels
        g.fillRoundRect(x + 7, y - 3, 11, 6, 3, 3);
        g.fillRoundRect(x + CAR_LENGTH - 18, y - 3, 11, 6, 3, 3);
        g.fillRoundRect(x + 7, y + CAR_HEIGHT - 3, 11, 6, 3, 3);
        g.fillRoundRect(x + CAR_LENGTH - 18, y + CAR_HEIGHT - 3, 11, 6, 3, 3);

        Color body = CarColors.forCar(car.getId());
        if (car.getStatus() == CarStatus.BLOCKED) {
            body = body.darker().darker();
        }
        g.setColor(body);
        g.fillRoundRect(x, y, CAR_LENGTH, CAR_HEIGHT, 12, 12);
        g.setColor(new Color(255, 255, 255, 170));       // windscreen
        g.fillRoundRect(x + CAR_LENGTH - 20, y + 4, 8, CAR_HEIGHT - 8, 4, 4);

        g.setColor(Color.WHITE);
        g.setFont(getFont().deriveFont(Font.BOLD, 12f));
        String letter = car.getName().substring(car.getName().length() - 1);
        g.drawString(letter, x + 12, y + CAR_HEIGHT / 2 + 5);

        if (current) {
            g.setColor(HIGHLIGHT);
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(x - 2, y - 2, CAR_LENGTH + 4, CAR_HEIGHT + 4, 14, 14);
        }
        drawCarTag(g, car, x, y);
    }

    /** Small tag above the car: rank when finished, effects otherwise. */
    private void drawCarTag(Graphics2D g, CarSnapshot car, int x, int y) {
        String tag;
        Color color;
        if (car.isFinished()) {
            tag = "#" + car.getFinishRank();
            color = new Color(0xFFC107);
        } else if (car.getStatus() == CarStatus.BLOCKED) {
            tag = "BLOCKED";
            color = new Color(0xEF5350);
        } else {
            tag = car.effectsLabel();
            color = car.isSlowed() ? new Color(0xB39DDB) : new Color(0xFFAB40);
        }
        if (tag.isEmpty()) {
            return;
        }
        g.setFont(getFont().deriveFont(Font.BOLD, 10f));
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(tag) + 8;
        int tagX = Math.min(x + CAR_LENGTH / 2 - w / 2, trackRight() - w);
        g.setColor(color);
        g.fillRoundRect(tagX, y - 17, w, 13, 6, 6);
        g.setColor(Color.BLACK);
        g.drawString(tag, tagX + 4, y - 7);
    }

    private void drawWeather(Graphics2D g, int laneCount, int laneHeight) {
        Weather weather = snapshot.getWeather();
        int left = trackLeft();
        int top = TOP_MARGIN;
        int width = trackRight() - trackLeft();
        int height = laneCount * laneHeight;

        if (weather == Weather.RAIN) {
            g.setColor(new Color(144, 202, 249, 150));
            g.setStroke(new BasicStroke(1.3f));
            for (int i = 0; i < 140; i++) {
                int rx = left + (int) ((i * 97L + frame * 13L) % width);
                int ry = top + (int) ((i * 53L + frame * 29L) % Math.max(1, height - 12));
                g.drawLine(rx, ry, rx - 4, ry + 11);
            }
        } else if (weather == Weather.FOG) {
            g.setColor(new Color(236, 239, 241, 115));
            g.fillRect(left, top, width, height);
        }
        g.setFont(getFont().deriveFont(Font.BOLD, 12f));
        String text = "Weather: " + weather.getDisplayName() + "  (x" + weather.getSpeedFactor() + ")";
        g.setColor(Color.WHITE);
        g.drawString(text, 8, 14);
    }

    private void drawWinnerBanner(Graphics2D g) {
        if (snapshot.getRaceStatus() == RaceStatus.RUNNING || snapshot.getRaceStatus() == RaceStatus.NOT_STARTED) {
            return;
        }
        String text;
        if (snapshot.getFinishingOrderIds().isEmpty()) {
            text = "Race stopped";
        } else {
            text = "Winner: " + snapshot.getCars().get(snapshot.getFinishingOrderIds().get(0)).getName();
        }
        g.setFont(getFont().deriveFont(Font.BOLD, 26f));
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(text) + 40;
        int x = (getWidth() - w) / 2;
        int y = getHeight() / 2 - 28;
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRoundRect(x, y, w, 50, 20, 20);
        g.setColor(new Color(0xFFD600));
        g.drawString(text, x + 20, y + 35);
    }

    private void drawCenteredText(Graphics2D g, String text, int y) {
        g.setColor(new Color(0xCFD8DC));
        g.setFont(getFont().deriveFont(Font.PLAIN, 18f));
        int w = g.getFontMetrics().stringWidth(text);
        g.drawString(text, (getWidth() - w) / 2, y);
    }

    static Color statusColor(CarStatus status) {
        switch (status) {
            case RUNNING:  return new Color(0xFFD600);
            case BLOCKED:  return new Color(0xEF5350);
            case FINISHED: return new Color(0x66BB6A);
            default:       return new Color(0xB0BEC5);
        }
    }
}
