package racegame.ui.gui;

import java.awt.Color;

/** One distinct color per car, used by every GUI panel. */
final class CarColors {

    private static final Color[] PALETTE = {
            new Color(0xE53935), // red
            new Color(0x1E88E5), // blue
            new Color(0x43A047), // green
            new Color(0xFB8C00), // orange
            new Color(0x8E24AA), // purple
            new Color(0x00ACC1), // teal
            new Color(0xD81B60), // pink
            new Color(0x6D4C41)  // brown
    };

    private CarColors() { }

    static Color forCar(int id) {
        return PALETTE[id % PALETTE.length];
    }
}
