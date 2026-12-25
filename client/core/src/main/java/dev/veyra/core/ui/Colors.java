// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

/** The launcher's colours. */
public final class Colors {
    public static final int BACKGROUND = 0xFF1D1E20;
    public static final int RAISED = 0xFF2F3134;
    public static final int EDGE = 0xFF3A3C3F;
    public static final int LINE = 0xFF303235;
    public static final int OFF = 0xFF4A4D50;
    public static final int TEXT = 0xFFF0F0EF;
    public static final int MUTED = 0xFFA3A5A7;
    public static final int KNOB = 0xFFC8C9CA;
    /** Over the blurred game. */
    public static final int DIM = 0x6B0C0D0F;
    /** Behind what modules show in the game. */
    public static final int CHIP = 0x9918191B;

    /** Something raised, with the mouse over it. */
    public static final int OVER = 0xFF3E4145;
    /** A row of a list, with the mouse over it. */
    public static final int ROW = 0xFF26282B;
    /** What cannot be pressed. */
    public static final int FAINT = 0xFF6F7275;

    public static final int WARNING = 0xFFFF8A7A;

    private Colors() {}

    public static int mix(int from, int to, float amount) {
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            mixed |= Math.round(a + (b - a) * amount) << shift;
        }
        return mixed;
    }
}
