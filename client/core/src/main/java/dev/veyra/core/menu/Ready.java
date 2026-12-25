// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

/**
 * Whether somebody is really looking. While the game loads, the window opens, gets larger or goes to full screen, or
 * the player is in another window, what happens in the first screen would be lost.
 */
final class Ready {
    /** How long everything has to stay as it is, in milliseconds. */
    static final long CALM = 900;

    /** A picture that takes longer than this says that something is still going on. */
    private static final long SLOW = 120;

    private long since = -1;
    private long last = -1;
    private int width;
    private int height;

    /** Call it once for each picture. */
    boolean look(long now, boolean watched, int wide, int high) {
        boolean calm = watched && wide == width && high == height && last >= 0 && now - last <= SLOW;
        last = now;
        width = wide;
        height = high;
        if (!calm) {
            since = now;
            return false;
        }
        return now - since >= CALM;
    }
}
