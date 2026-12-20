package racegame.ui.gui;

import racegame.model.CarSnapshot;
import racegame.model.RaceSnapshot;
import racegame.model.RaceStatus;
import racegame.model.Weather;
import racegame.util.Format;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;

/**
 * Side panel that makes the scheduling visible: cycle number, the car holding
 * the turn, the cyclic ready queue with each car's status, and the finishing order.
 */
final class SchedulerPanel extends JPanel {

    private static final Color TEXT = new Color(0xECEFF1);
    private static final Color MUTED = new Color(0x90A4AE);
    private static final Color ACCENT = new Color(0xFFD600);

    private RaceSnapshot snapshot;

    SchedulerPanel() {
        setPreferredSize(new Dimension(290, 420));
        setBackground(new Color(0x1C262B));
    }

    void update(RaceSnapshot newSnapshot) {
        this.snapshot = newSnapshot;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        try {
            int y = 26;
            g.setColor(ACCENT);
            g.setFont(getFont().deriveFont(Font.BOLD, 15f));
            g.drawString("ROUND-ROBIN SCHEDULER", 14, y);
            if (snapshot == null) {
                g.setColor(MUTED);
                g.setFont(getFont().deriveFont(12f));
                g.drawString("Waiting for the race to start...", 14, y + 28);
                return;
            }
            y = drawStatus(g, y + 28);
            y = drawQueue(g, y + 16);
            drawFinishingOrder(g, y + 16);
        } finally {
            g.dispose();
        }
    }

    private int drawStatus(Graphics2D g, int y) {
        CarSnapshot current = snapshot.getCurrentCar();
        Weather weather = snapshot.getWeather();
        y = row(g, "Cycle", String.valueOf(snapshot.getCycle()), y);
        String turn = current != null ? current.getName()
                : snapshot.getRaceStatus() == RaceStatus.RUNNING ? "- (context switch)" : "-";
        y = row(g, "Current turn", turn, y);
        y = row(g, "Time quantum", snapshot.getQuantumSteps() + " steps", y);
        y = row(g, "Weather", weather.getDisplayName() + " (x" + weather.getSpeedFactor() + ")", y);
        y = row(g, "Race", snapshot.getRaceStatus().toString(), y);
        return y;
    }

    private int row(Graphics2D g, String label, String value, int y) {
        g.setFont(getFont().deriveFont(12f));
        g.setColor(MUTED);
        g.drawString(label, 14, y);
        g.setColor(TEXT);
        g.setFont(getFont().deriveFont(Font.BOLD, 12f));
        g.drawString(value, 120, y);
        return y + 20;
    }

    private int drawQueue(Graphics2D g, int y) {
        g.setColor(ACCENT);
        g.setFont(getFont().deriveFont(Font.BOLD, 13f));
        g.drawString("Cyclic turn order", 14, y);
        y += 10;

        for (CarSnapshot car : snapshot.getCars()) {
            boolean current = car.getId() == snapshot.getCurrentCarId();
            if (current) {
                g.setColor(new Color(255, 214, 0, 45));
                g.fillRoundRect(8, y, getWidth() - 16, 24, 8, 8);
                g.setColor(ACCENT);
                g.fillPolygon(new int[]{14, 22, 14}, new int[]{y + 6, y + 12, y + 18}, 3);
            }
            g.setColor(CarColors.forCar(car.getId()));
            g.fillOval(28, y + 6, 12, 12);

            g.setFont(getFont().deriveFont(Font.BOLD, 12f));
            g.setColor(car.isFinished() ? MUTED : TEXT);
            g.drawString(car.getName(), 46, y + 16);

            g.setFont(getFont().deriveFont(11f));
            g.setColor(TrackPanel.statusColor(car.getStatus()));
            g.drawString(car.getStatus() + (car.isFinished() ? " (skipped)" : ""), 104, y + 16);

            g.setColor(MUTED);
            String pos = Format.num(car.getPosition());
            g.drawString(pos, getWidth() - 14 - g.getFontMetrics().stringWidth(pos), y + 16);
            y += 26;
        }
        g.setColor(MUTED);
        g.setFont(getFont().deriveFont(Font.ITALIC, 11f));
        g.drawString("after the last car the order wraps to the first", 14, y + 10);
        return y + 14;
    }

    private void drawFinishingOrder(Graphics2D g, int y) {
        g.setColor(ACCENT);
        g.setFont(getFont().deriveFont(Font.BOLD, 13f));
        g.drawString("Finishing order", 14, y);
        y += 20;

        List<Integer> order = snapshot.getFinishingOrderIds();
        g.setFont(getFont().deriveFont(12f));
        if (order.isEmpty()) {
            g.setColor(MUTED);
            g.drawString("nobody has finished yet", 14, y);
            return;
        }
        for (int rank = 0; rank < order.size(); rank++) {
            CarSnapshot car = snapshot.getCars().get(order.get(rank));
            g.setColor(rank == 0 ? ACCENT : TEXT);
            g.drawString(Format.ordinal(rank + 1) + "   " + car.getName()
                    + "   (cycle " + car.getFinishCycle() + ")", 14, y);
            y += 18;
        }
    }
}
