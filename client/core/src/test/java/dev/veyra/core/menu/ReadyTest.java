// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ReadyTest {
    private final Ready ready = new Ready();

    /** Looks at 50 pictures a second, and returns when it was ready, or -1. */
    private long watch(long from, long until, boolean watched, int wide) {
        for (long now = from; now < until; now += 20) {
            if (ready.look(now, watched, wide, 720)) {
                return now;
            }
        }
        return -1;
    }

    @Test
    void waitsUntilTheWindowIsCalm() {
        assertEquals(Ready.CALM, watch(0, 5000, true, 1280));
    }

    @Test
    void waitsWhileNobodyLooks() {
        assertEquals(-1, watch(0, 60_000, false, 1280));
        assertEquals(60_000 + Ready.CALM - 20, watch(60_000, 90_000, true, 1280));
    }

    @Test
    void startsAgainWhenTheWindowChanges() {
        assertEquals(-1, watch(0, 800, true, 1280));
        // It is made larger...
        assertEquals(800 + Ready.CALM, watch(800, 5000, true, 1920));
    }

    @Test
    void startsAgainWhenAPictureTakesLong() {
        assertEquals(-1, watch(0, 800, true, 1280));
        // ...or something was being loaded.
        assertEquals(2000 + Ready.CALM, watch(2000, 5000, true, 1280));
    }
}
