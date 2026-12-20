package racegame;

import javax.swing.JPanel;
import java.awt.*;

/** Draws the latest snapshot: lanes, boost zones, obstacles, cars and the weather. */
final class TrackPanel extends JPanel {
    private static final Color[] CAR_COLORS = {new Color(0xE53935), new Color(0x1E88E5), new Color(0x43A047),
            new Color(0xFB8C00), new Color(0x8E24AA), new Color(0x00ACC1), new Color(0xD81B60), new Color(0x6D4C41)};
    private static final Color HIGHLIGHT = new Color(0xFFD600);
    private static final int LEFT = 150, RIGHT = 80, TOP = 34, CAR_W = 54, CAR_H = 24;

    private Snapshot s;
    private int frame;   // animates the rain

    TrackPanel() {
        setPreferredSize(new Dimension(900, 420));
        setBackground(new Color(0x263238));
    }

    void show(Snapshot snapshot) {
        s = snapshot;
        frame++;
        repaint();
    }

    static Color color(int carId) { return CAR_COLORS[carId % CAR_COLORS.length]; }

    static Color statusColor(Car.Status status) {
        return switch (status) {
            case RUNNING -> HIGHLIGHT;
            case BLOCKED -> new Color(0xEF5350);
            case FINISHED -> new Color(0x66BB6A);
            default -> new Color(0xB0BEC5);
        };
    }

    static Graphics2D smooth(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    /** x of a track position; a finished car's nose touches the finish line. */
    private int x(double position) {
        return LEFT + CAR_W + (int) Math.round(position / s.track().finish * (getWidth() - LEFT - RIGHT - CAR_W));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = smooth(graphics);
        if (s == null) {
            text(g, "Choose the settings above and press  Start Race", getWidth() / 2 - 200, getHeight() / 2, Color.LIGHT_GRAY, 18, false);
            return;
        }
        int lanes = s.cars().size();
        int laneH = (getHeight() - TOP - 14) / lanes;
        int bottom = TOP + lanes * laneH, right = getWidth() - RIGHT;

        g.setColor(new Color(0x37474F));                                          // asphalt + lane lines
        g.fillRect(LEFT, TOP, right - LEFT, lanes * laneH);
        g.setColor(new Color(255, 255, 255, 120));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{14f, 10f}, 0f));
        for (int i = 1; i < lanes; i++) g.drawLine(LEFT, TOP + i * laneH, right, TOP + i * laneH);
        g.setStroke(new BasicStroke(1f));

        for (int i = 0; i <= 10; i++) {                                           // distance ruler
            double pos = s.track().finish * i / 10;
            g.setColor(new Color(0xB0BEC5));
            g.drawLine(x(pos), TOP - 6, x(pos), TOP);
            text(g, String.valueOf(Math.round(pos)), x(pos) - 8, TOP - 9, new Color(0xB0BEC5), 11, false);
        }
        for (Track.BoostZone z : s.track().zones) {                               // boost zones
            g.setColor(new Color(76, 175, 80, 90));
            g.fillRect(x(z.start()), TOP, x(z.end()) - x(z.start()), lanes * laneH);
            text(g, "BOOST x" + Track.BOOST, x(z.start()) + 2, bottom + 12, new Color(0xA5D6A7), 10, true);
        }
        g.setColor(Color.WHITE);                                                  // start + finish line
        g.fillRect(x(0) - 2, TOP, 3, lanes * laneH);
        for (int row = 0; row * 6 < lanes * laneH; row++) {
            for (int c = 0; c < 2; c++) {
                g.setColor((row + c) % 2 == 0 ? Color.WHITE : Color.BLACK);
                g.fillRect(right - 12 + c * 6, TOP + row * 6, 6, 6);
            }
        }
        for (Track.Obstacle o : s.track().obstacles) {                            // obstacles
            int ox = x(o.position()), cy = TOP + o.lane() * laneH + laneH / 2;
            if (o.kind() == Track.Kind.OIL) {
                g.setColor(new Color(10, 10, 10, 230));
                g.fillOval(ox - 11, cy - 7, 22, 14);
                g.setColor(new Color(150, 110, 230));
                g.drawOval(ox - 11, cy - 7, 22, 14);
            } else {
                Polygon rock = new Polygon(new int[]{ox - 10, ox - 4, ox + 5, ox + 10, ox + 3},
                        new int[]{cy + 7, cy - 7, cy - 8, cy + 7, cy + 9}, 5);
                g.setColor(new Color(0xA1887F));
                g.fillPolygon(rock);
                g.setColor(new Color(0x5D4037));
                g.drawPolygon(rock);
            }
        }
        for (Snapshot.CarView car : s.cars()) drawCar(g, car, laneH, right);

        if (s.weather() == Track.Weather.RAIN) {                                  // weather overlay
            g.setColor(new Color(144, 202, 249, 150));
            for (int i = 0; i < 140; i++) {
                int rx = LEFT + (int) ((i * 97L + frame * 13L) % (right - LEFT));
                int ry = TOP + (int) ((i * 53L + frame * 29L) % Math.max(1, lanes * laneH - 12));
                g.drawLine(rx, ry, rx - 4, ry + 11);
            }
        } else if (s.weather() == Track.Weather.FOG) {
            g.setColor(new Color(236, 239, 241, 115));
            g.fillRect(LEFT, TOP, right - LEFT, lanes * laneH);
        }
        text(g, "Weather: " + s.weather() + "  (x" + s.weather().factor + ")", 8, 14, Color.WHITE, 12, true);

        if (s.phase() == RaceState.Phase.FINISHED || s.phase() == RaceState.Phase.STOPPED) {   // winner banner
            String banner = s.finishOrder().isEmpty() ? "Race stopped" : "Winner: " + s.cars().get(s.finishOrder().get(0)).name();
            g.setFont(getFont().deriveFont(Font.BOLD, 26f));
            int w = g.getFontMetrics().stringWidth(banner) + 40, bx = (getWidth() - w) / 2, by = getHeight() / 2 - 28;
            g.setColor(new Color(0, 0, 0, 170));
            g.fillRoundRect(bx, by, w, 50, 20, 20);
            text(g, banner, bx + 20, by + 35, HIGHLIGHT, 26, true);
        }
        g.dispose();
    }

    private void drawCar(Graphics2D g, Snapshot.CarView car, int laneH, int right) {
        int top = TOP + car.id() * laneH, cy = top + laneH / 2;
        int cx = x(car.position()) - CAR_W, y = cy - CAR_H / 2;
        boolean active = car.id() == s.currentCar();

        if (active) {                                                             // lane label highlight
            g.setColor(new Color(255, 214, 0, 50));
            g.fillRect(0, top, LEFT, laneH);
            g.setColor(HIGHLIGHT);
            g.fillPolygon(new int[]{6, 16, 6}, new int[]{cy - 7, cy, cy + 7}, 3);
            g.setColor(new Color(255, 214, 0, 120));                              // glow around the car
            g.fillRoundRect(cx - 5, y - 5, CAR_W + 10, CAR_H + 10, 16, 16);
        }
        g.setColor(color(car.id()));
        g.fillRoundRect(22, cy - 7, 14, 14, 4, 4);
        text(g, car.name(), 42, cy - 2, Color.WHITE, 13, true);
        text(g, car.status().toString(), 42, cy + 12, statusColor(car.status()), 11, false);
        text(g, RaceState.fmt(car.position()), right + 8, cy + 5, Color.WHITE, 13, true);

        if (car.nitro()) {                                                        // nitro flame
            g.setColor(new Color(0xFF6D00));
            g.fillPolygon(new int[]{cx, cx - 16, cx}, new int[]{y + 5, cy, y + CAR_H - 5}, 3);
        }
        g.setColor(Color.BLACK);                                                  // wheels
        for (int wx : new int[]{cx + 7, cx + CAR_W - 18}) {
            g.fillRoundRect(wx, y - 3, 11, 6, 3, 3);
            g.fillRoundRect(wx, y + CAR_H - 3, 11, 6, 3, 3);
        }
        Color body = color(car.id());
        g.setColor(car.status() == Car.Status.BLOCKED ? body.darker().darker() : body);
        g.fillRoundRect(cx, y, CAR_W, CAR_H, 12, 12);
        g.setColor(new Color(255, 255, 255, 170));
        g.fillRoundRect(cx + CAR_W - 20, y + 4, 8, CAR_H - 8, 4, 4);
        text(g, car.name().substring(4), cx + 12, cy + 5, Color.WHITE, 12, true);
        if (active) {
            g.setColor(HIGHLIGHT);
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(cx - 2, y - 2, CAR_W + 4, CAR_H + 4, 14, 14);
            g.setStroke(new BasicStroke(1f));
        }

        String tag = car.finished() ? "#" + car.rank() : car.status() == Car.Status.BLOCKED ? "BLOCKED" : car.effects();
        if (!tag.isEmpty()) {                                                     // small tag above the car
            g.setFont(getFont().deriveFont(Font.BOLD, 10f));
            int w = g.getFontMetrics().stringWidth(tag) + 8, tx = Math.min(cx + CAR_W / 2 - w / 2, right - w);
            g.setColor(car.finished() ? new Color(0xFFC107) : car.status() == Car.Status.BLOCKED
                    ? new Color(0xEF5350) : car.slowed() ? new Color(0xB39DDB) : new Color(0xFFAB40));
            g.fillRoundRect(tx, y - 17, w, 13, 6, 6);
            text(g, tag, tx + 4, y - 7, Color.BLACK, 10, true);
        }
    }

    private void text(Graphics2D g, String text, int x, int y, Color color, float size, boolean bold) {
        g.setColor(color);
        g.setFont(getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, size));
        g.drawString(text, x, y);
    }
}
