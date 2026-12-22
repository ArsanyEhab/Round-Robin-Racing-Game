package racegame;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * The GUI window (bonus). The race runs on the main thread and the car threads;
 * this window lives on the Swing thread. They only talk through a queue of start
 * requests (GUI -> main) and events carrying immutable snapshots (race -> GUI).
 */
final class RaceWindow extends JFrame implements RaceListener {
    private final BlockingQueue<Config> startRequests = new LinkedBlockingQueue<>();
    private final TrackPanel track = new TrackPanel();
    private final SidePanel side = new SidePanel();
    private final JTextArea log = new JTextArea();
    private final JSpinner cars, distance, quantum, delay;
    private final JSpinner[] speeds = new JSpinner[Config.DEFAULT_SPEEDS.length];   // one per possible car
    private final JLabel[] speedLabels = new JLabel[speeds.length];
    private final JCheckBox bonus, stopAtWinner;
    private final JButton startButton = new JButton("Start Race"), stopButton = new JButton("Stop");
    private final Config defaults;
    private volatile Scheduler current;
    private int races = 0;

    private RaceWindow(Config defaults) {
        super("Round-Robin Racing Game - CSE233 Operating Systems");
        this.defaults = defaults;
        cars = spinner(defaults.cars, 3, 8, 1);
        distance = spinner((int) defaults.distance, 20, 1000, 10);
        quantum = spinner(defaults.quantum, 1, 20, 1);
        delay = spinner(Math.max(10, defaults.delayMs), 10, 1000, 10);
        bonus = new JCheckBox("Bonus features", defaults.bonus);
        stopAtWinner = new JCheckBox("Stop at first winner", defaults.stopAtWinner);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        for (Object o : new Object[]{"Cars:", cars, "Finish:", distance, "Quantum (steps):", quantum,
                "ms / step:", delay, bonus, stopAtWinner, startButton, stopButton}) {
            controls.add(o instanceof String text ? new JLabel(text) : (Component) o);
        }
        JPanel speedRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        speedRow.add(new JLabel("Speed (units / step):"));
        for (int id = 0; id < speeds.length; id++) {
            speeds[id] = speedSpinner(defaults.speedOf(id));
            speedLabels[id] = new JLabel(Car.nameOf(id));
            speedRow.add(speedLabels[id]);
            speedRow.add(speeds[id]);
        }
        cars.addChangeListener(e -> showSpeedFields());
        showSpeedFields();
        JPanel settings = new JPanel(new GridLayout(2, 1));
        settings.add(controls);
        settings.add(speedRow);

        startButton.addActionListener(e -> requestStart());
        stopButton.addActionListener(e -> { Scheduler s = current; if (s != null) s.requestStop(); });

        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        log.setBackground(new Color(0x101619));
        log.setForeground(new Color(0xCFD8DC));
        JScrollPane logScroll = new JScrollPane(log);
        logScroll.setPreferredSize(new Dimension(1200, 190));
        logScroll.setBorder(BorderFactory.createTitledBorder("Scheduler log"));

        add(settings, BorderLayout.NORTH);
        add(track, BorderLayout.CENTER);
        add(side, BorderLayout.EAST);
        add(logScroll, BorderLayout.SOUTH);
        setRunning(false);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        pack();
        setMinimumSize(new Dimension(1100, 680));
        setLocationRelativeTo(null);
    }

    static RaceWindow open(Config defaults) throws InterruptedException {
        RaceWindow[] window = new RaceWindow[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                window[0] = new RaceWindow(defaults);
                window[0].setVisible(true);
                if (defaults.autostart) window[0].requestStart();
            });
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        }
        return window[0];
    }

    /** Main thread: blocks (no busy waiting) until the user presses Start. */
    Config waitForStart() throws InterruptedException { return startRequests.take(); }
    void attach(Scheduler scheduler)                   { current = scheduler; }

    @Override
    public void onEvent(Event event, String message, Snapshot s) {
        SwingUtilities.invokeLater(() -> {               // never block the race thread
            track.show(s);
            side.show(s);
            if (event == Event.STEP) return;
            append((event == Event.START ? "" : "[cycle " + s.cycle() + "] ") + (event == Event.BONUS ? "  * " : "") + message);
        });
    }

    void showResults(Scheduler.Result result) {
        SwingUtilities.invokeLater(() -> { append(ConsoleView.results(result)); setRunning(false); });
    }

    private void requestStart() {
        Config c = new Config();
        c.cars = (Integer) cars.getValue();
        c.distance = (Integer) distance.getValue();
        c.quantum = (Integer) quantum.getValue();
        c.delayMs = (Integer) delay.getValue();
        c.bonus = bonus.isSelected();
        c.stopAtWinner = stopAtWinner.isSelected();
        c.speeds = Arrays.stream(speeds).mapToDouble(s -> (Double) s.getValue()).toArray();
        c.seed = races++ == 0 ? defaults.seed : System.nanoTime();   // new track for every new race
        log.setText("");
        setRunning(true);
        startRequests.offer(c.validate());
    }

    private void setRunning(boolean running) {
        for (JComponent c : new JComponent[]{cars, distance, quantum, delay, bonus, stopAtWinner, startButton}) {
            c.setEnabled(!running);
        }
        for (JSpinner speed : speeds) speed.setEnabled(!running);
        startButton.setText(races == 0 ? "Start Race" : "New Race");
        stopButton.setEnabled(running);
    }

    /** Shows one speed field for every car that takes part in the race. */
    private void showSpeedFields() {
        for (int id = 0; id < speeds.length; id++) {
            boolean used = id < (Integer) cars.getValue();
            speeds[id].setVisible(used);
            speedLabels[id].setVisible(used);
        }
    }

    private void append(String text) {
        log.append(text + "\n");
        log.setCaretPosition(log.getDocument().getLength());
    }

    private static JSpinner spinner(int value, int min, int max, int step) {
        return new JSpinner(new SpinnerNumberModel(Math.max(min, Math.min(max, value)), min, max, step));
    }

    /** 0.5 to 20 units per step; the range widens if --speeds asked for a value outside it. */
    private static JSpinner speedSpinner(double value) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, Math.min(0.5, value), Math.max(20.0, value), 0.1));
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, "0.0##");
        editor.getTextField().setColumns(4);
        spinner.setEditor(editor);
        return spinner;
    }

    /** Makes the scheduling visible: cycle, current turn, cyclic order and finishing order. */
    private static final class SidePanel extends JPanel {
        private static final Color TEXT = new Color(0xECEFF1), MUTED = new Color(0x90A4AE), ACCENT = new Color(0xFFD600);
        private Snapshot s;

        SidePanel() {
            setPreferredSize(new Dimension(290, 420));
            setBackground(new Color(0x1C262B));
        }

        void show(Snapshot snapshot) { s = snapshot; repaint(); }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = TrackPanel.smooth(graphics);
            text(g, "ROUND-ROBIN SCHEDULER", 14, 26, ACCENT, 15, true);
            if (s == null) return;
            Snapshot.CarView cur = s.current();
            String[][] rows = {{"Cycle", "" + s.cycle()},
                    {"Current turn", cur != null ? cur.name() : s.phase() == RaceState.Phase.RUNNING ? "- (context switch)" : "-"},
                    {"Time quantum", s.quantum() + " steps"},
                    {"Weather", s.weather() + " (x" + s.weather().factor + ")"},
                    {"Race", s.phase().toString()}};
            int y = 54;
            for (String[] row : rows) {
                text(g, row[0], 14, y, MUTED, 12, false);
                text(g, row[1], 120, y, TEXT, 12, true);
                y += 20;
            }
            text(g, "Cyclic turn order", 14, y += 16, ACCENT, 13, true);
            y += 10;
            for (Snapshot.CarView car : s.cars()) {
                if (car.id() == s.currentCar()) {
                    g.setColor(new Color(255, 214, 0, 45));
                    g.fillRoundRect(8, y, getWidth() - 16, 24, 8, 8);
                    g.setColor(ACCENT);
                    g.fillPolygon(new int[]{14, 22, 14}, new int[]{y + 6, y + 12, y + 18}, 3);
                }
                g.setColor(TrackPanel.color(car.id()));
                g.fillOval(28, y + 6, 12, 12);
                text(g, car.name(), 46, y + 16, car.finished() ? MUTED : TEXT, 12, true);
                text(g, car.status() + (car.finished() ? " (skipped)" : ""), 104, y + 16, TrackPanel.statusColor(car.status()), 11, false);
                text(g, fmt(car.position()), getWidth() - 50, y + 16, MUTED, 11, false);
                y += 26;
            }
            text(g, "after the last car the order wraps to the first", 14, y + 10, MUTED, 11, false);
            text(g, "Finishing order", 14, y += 40, ACCENT, 13, true);
            if (s.finishOrder().isEmpty()) text(g, "nobody has finished yet", 14, y + 20, MUTED, 12, false);
            for (int i = 0; i < s.finishOrder().size(); i++) {
                Snapshot.CarView car = s.cars().get(s.finishOrder().get(i));
                text(g, "#" + (i + 1) + "   " + car.name() + "   (cycle " + car.finishCycle() + ")",
                        14, y += 20, i == 0 ? ACCENT : TEXT, 12, false);
            }
            g.dispose();
        }

        private static String fmt(double v) { return RaceState.fmt(v); }

        private void text(Graphics2D g, String text, int x, int y, Color color, float size, boolean bold) {
            g.setColor(color);
            g.setFont(getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, size));
            g.drawString(text, x, y);
        }
    }
}
