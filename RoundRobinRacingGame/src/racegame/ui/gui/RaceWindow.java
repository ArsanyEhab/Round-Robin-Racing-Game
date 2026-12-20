package racegame.ui.gui;

import racegame.config.RaceConfig;
import racegame.core.RaceGame;
import racegame.events.RaceEvent;
import racegame.events.RaceEventType;
import racegame.events.RaceListener;
import racegame.model.RaceResult;
import racegame.ui.ResultFormatter;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The main window (bonus feature: graphical animation).
 *
 * <p>Threading: the race runs on the MAIN thread (the scheduler) and the car
 * threads. This window lives on the Swing event thread. The two sides only
 * talk through:
 * <ul>
 *   <li>a {@link BlockingQueue} of start requests (GUI -> main thread), and</li>
 *   <li>race events carrying immutable snapshots (race -> GUI, via
 *       {@link SwingUtilities#invokeLater}).</li>
 * </ul>
 */
public final class RaceWindow extends JFrame implements RaceListener {

    private static final int MAX_LOG_CHARS = 200_000;

    private final BlockingQueue<RaceConfig> startRequests = new LinkedBlockingQueue<>();
    private final SetupPanel setupPanel;
    private final TrackPanel trackPanel = new TrackPanel();
    private final SchedulerPanel schedulerPanel = new SchedulerPanel();
    private final JTextArea logArea = new JTextArea();
    private volatile RaceGame currentGame;

    private RaceWindow(RaceConfig defaults) {
        super("Round-Robin Racing Game - CSE233 Operating Systems");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setupPanel = new SetupPanel(defaults, this::requestStart, this::requestStop);

        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        logArea.setBackground(new Color(0x101619));
        logArea.setForeground(new Color(0xCFD8DC));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setPreferredSize(new Dimension(1200, 190));
        logScroll.setBorder(BorderFactory.createTitledBorder("Scheduler log"));

        JPanel center = new JPanel(new BorderLayout());
        center.add(trackPanel, BorderLayout.CENTER);
        center.add(schedulerPanel, BorderLayout.EAST);

        setLayout(new BorderLayout());
        add(setupPanel, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(logScroll, BorderLayout.SOUTH);
        pack();
        setMinimumSize(new Dimension(1100, 680));
        setLocationRelativeTo(null);
    }

    /** Creates and shows the window on the Swing thread and returns it. */
    public static RaceWindow open(RaceConfig defaults) throws InterruptedException {
        AtomicReference<RaceWindow> window = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                RaceWindow w = new RaceWindow(defaults);
                w.setVisible(true);
                window.set(w);
                if (defaults.isAutoStart()) {
                    w.requestStart();
                }
            });
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Could not open the window", e.getCause());
        }
        return window.get();
    }

    /** Called by the main thread: blocks (no busy waiting) until the user presses Start. */
    public RaceConfig waitForStartRequest() throws InterruptedException {
        return startRequests.take();
    }

    /** Lets the Stop button reach the race that is currently running. */
    public void attachGame(RaceGame game) {
        this.currentGame = game;
    }

    @Override
    public void onRaceEvent(RaceEvent event) {
        SwingUtilities.invokeLater(() -> handleEvent(event));
    }

    public void showResults(RaceResult result) {
        SwingUtilities.invokeLater(() -> {
            appendLog(ResultFormatter.format(result));
            setupPanel.setRunning(false);
        });
    }

    // ---------------------------------------------------- Swing thread only

    private void handleEvent(RaceEvent event) {
        trackPanel.update(event.getSnapshot());
        schedulerPanel.update(event.getSnapshot());
        if (event.getType() == RaceEventType.STEP) {
            return;
        }
        String prefix = event.getType() == RaceEventType.RACE_STARTED
                ? "" : "[cycle " + event.getSnapshot().getCycle() + "] ";
        if (event.getType() == RaceEventType.BONUS_EVENT) {
            prefix += "  * ";
        }
        appendLog(prefix + event.getMessage());
    }

    private void requestStart() {
        try {
            RaceConfig config = setupPanel.buildConfig();
            setupPanel.setRunning(true);
            logArea.setText("");
            startRequests.offer(config);
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Invalid settings", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void requestStop() {
        RaceGame game = currentGame;
        if (game != null) {
            game.requestStop();
        }
    }

    private void appendLog(String text) {
        logArea.append(text + System.lineSeparator());
        if (logArea.getDocument().getLength() > MAX_LOG_CHARS) {
            logArea.replaceRange("", 0, logArea.getDocument().getLength() - MAX_LOG_CHARS);
        }
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }
}
