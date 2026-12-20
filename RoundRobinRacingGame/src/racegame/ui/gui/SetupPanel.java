package racegame.ui.gui;

import racegame.config.RaceConfig;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.Color;
import java.awt.FlowLayout;
import java.util.Random;

/** The configuration bar at the top of the window (cars, distance, quantum, ...). */
final class SetupPanel extends JPanel {

    private final RaceConfig defaults;
    private final JSpinner carsSpinner;
    private final JSpinner distanceSpinner;
    private final JSpinner quantumSpinner;
    private final JSpinner delaySpinner;
    private final JCheckBox bonusBox;
    private final JCheckBox stopAtWinnerBox;
    private final JButton startButton = new JButton("Start Race");
    private final JButton stopButton = new JButton("Stop");
    private final Random seedSource = new Random();
    private int racesStarted = 0;

    SetupPanel(RaceConfig defaults, Runnable onStart, Runnable onStop) {
        super(new FlowLayout(FlowLayout.LEFT, 10, 8));
        this.defaults = defaults.copy();
        setBackground(new Color(0xECEFF1));
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xB0BEC5)));

        carsSpinner = spinner(defaults.getNumberOfCars(), RaceConfig.MIN_CARS, RaceConfig.MAX_CARS, 1);
        distanceSpinner = spinner((int) defaults.getFinishDistance(), 20, 1000, 10);
        quantumSpinner = spinner(defaults.getQuantumSteps(), RaceConfig.MIN_QUANTUM, RaceConfig.MAX_QUANTUM, 1);
        delaySpinner = spinner(defaults.getStepDelayMs(), 10, 1000, 10);
        bonusBox = new JCheckBox("Bonus features", defaults.isBonusEnabled());
        stopAtWinnerBox = new JCheckBox("Stop at first winner", defaults.isStopAtFirstWinner());
        bonusBox.setOpaque(false);
        stopAtWinnerBox.setOpaque(false);
        bonusBox.setToolTipText("Obstacles, boost zones, weather thread and random events");

        add(new JLabel("Cars:"));
        add(carsSpinner);
        add(new JLabel("Finish:"));
        add(distanceSpinner);
        add(new JLabel("Quantum (steps):"));
        add(quantumSpinner);
        add(new JLabel("ms / step:"));
        add(delaySpinner);
        add(bonusBox);
        add(stopAtWinnerBox);
        add(startButton);
        add(stopButton);

        startButton.addActionListener(e -> onStart.run());
        stopButton.addActionListener(e -> onStop.run());
        setRunning(false);
    }

    /** Reads the current inputs into a new configuration. */
    RaceConfig buildConfig() {
        RaceConfig config = defaults.copy();
        config.setGuiMode(true);
        config.setNumberOfCars((Integer) carsSpinner.getValue());
        config.setFinishDistance((Integer) distanceSpinner.getValue());
        config.setQuantumSteps((Integer) quantumSpinner.getValue());
        config.setStepDelayMs((Integer) delaySpinner.getValue());
        config.setBonusEnabled(bonusBox.isSelected());
        config.setStopAtFirstWinner(stopAtWinnerBox.isSelected());
        if (racesStarted++ > 0) {
            config.setRandomSeed(seedSource.nextLong());   // a new track for every new race
        }
        return config;
    }

    /** While a race runs, the settings are locked and only "Stop" is enabled. */
    void setRunning(boolean running) {
        carsSpinner.setEnabled(!running);
        distanceSpinner.setEnabled(!running);
        quantumSpinner.setEnabled(!running);
        delaySpinner.setEnabled(!running);
        bonusBox.setEnabled(!running);
        stopAtWinnerBox.setEnabled(!running);
        startButton.setEnabled(!running);
        startButton.setText(racesStarted == 0 ? "Start Race" : "New Race");
        stopButton.setEnabled(running);
    }

    private static JSpinner spinner(int value, int min, int max, int step) {
        int clamped = Math.max(min, Math.min(max, value));
        return new JSpinner(new SpinnerNumberModel(clamped, min, max, step));
    }
}
