// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class PassTest {
    private static final String HASH = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test
    void onlyTheRightPassOpens() {
        assertTrue(Pass.opens(HASH, "abc"));
        assertFalse(Pass.opens(HASH, "abd"));
        assertFalse(Pass.opens(HASH, ""));
    }

    @Test
    void thePassIsTheFirstLine() throws IOException {
        assertEquals("abc", Pass.told(new ByteArrayInputStream("abc\r\nmore".getBytes(StandardCharsets.UTF_8))));
        assertEquals("", Pass.told(new ByteArrayInputStream(new byte[0])));
    }
}
