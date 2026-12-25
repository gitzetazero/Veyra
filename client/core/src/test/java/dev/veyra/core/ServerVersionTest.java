// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.veyra.core.ServerVersion.Answer;
import dev.veyra.core.ServerVersion.Known;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ServerVersionTest {
    private static final int OWN = 1000;
    private static final List<Known> KNOWN = List.of(
            new Known(OWN, List.of("26.4.1")),
            new Known(774, List.of("1.21.11")),
            new Known(767, List.of("1.21", "1.21.1")),
            new Known(765, List.of("1.20.3", "1.20.4")),
            new Known(754, List.of("1.16.4", "1.16.5")),
            new Known(340, List.of("1.12.2")),
            new Known(47, List.of("1.8", "1.8.8", "1.8.9")));

    private final List<Integer> asked = new ArrayList<>();

    /** A server that repeats the number of whoever asks, if it lets them in. */
    private int behind(String name, int other, Integer... lets) {
        asked.clear();
        Set<Integer> all = Set.of(lets);
        return ServerVersion.find(KNOWN, OWN, number -> {
            asked.add(number);
            return new Answer(all.contains(number) ? number : other, name);
        });
    }

    @Test
    void aServerSaysItsOwnVersion() {
        assertEquals(47, behind("Paper 1.8.8", 47));
        assertEquals(765, behind("1.20.4", 765));
        assertEquals(OWN, behind("26.4.1", OWN));
        assertEquals(1, asked.size());
    }

    @Test
    void anOldGameThatLetsEverybodyInIsFound() {
        assertEquals(47, behind("PaperSpigot 1.8.8", 47, 47, 340, 754, 765, OWN));
        assertEquals(754, behind("§aPaper-1.16.5-R0.1", 754, 754, 765, OWN));
        assertEquals(2, asked.size());
    }

    @Test
    void aServerForManyVersionsIsPlayedWithThisOne() {
        for (String name : List.of("1.8 - 26.4", "1.8.x-1.21.x", "1.8+", "≥1.8", "Requires MC 1.8 / 1.21", "Lobby")) {
            assertEquals(OWN, behind(name, 47, 47, 767, OWN), name);
        }
        assertEquals(OWN, behind("Waterfall 1.21", 767, 47, 767, OWN));
    }

    @Test
    void aNameMadeToWasteTimeIsReadAtOnce() {
        String nines = "9".repeat(200_000);
        for (String name : List.of(nines, "1." + nines, "1.8." + nines, "9.".repeat(100_000))) {
            assertTimeoutPreemptively(Duration.ofSeconds(2), () -> assertEquals(OWN, behind(name, 47, 47, OWN)));
        }
    }

    @Test
    void theNameHasToBeTrue() {
        assertEquals(OWN, behind("Paper 1.8.8", 765, 765, OWN));
    }

    @Test
    void aSillyNumberIsNotBelieved() {
        assertEquals(340, behind("§cSolo 1.12.2", -1, 340));
        assertEquals(767, behind("1.16.x - 1.21.x", 9999, 754, 767));
        assertEquals(765, behind("Mantenimiento", -1, 765));
        assertTrue(asked.size() <= 7);
        assertEquals(754, behind("Usa la 1.16.5", -1));
        assertEquals(OWN, behind("Mantenimiento", -1));
    }

    @Test
    void aProxyLetsInWhatTheServerBehindDoesNot() {
        String name = "Velocity 1.7.2-26.4.1";
        assertEquals(OWN, behind(name, 774, 47, 340, 754, 765, 767, 774, OWN));
        assertEquals(1, asked.size());
        assertEquals(767, wanted("Outdated client! Please use 1.21.1"));
        assertEquals(767, wanted("§cNecesitas la versión §e1.21.1§c para entrar en Survival"));
        assertEquals(774, wanted("Only 1.16.5 - 1.21.11 can come in"));
        assertEquals(754, wanted("Only 1.16.5 - 1.21.11 can come in", OWN, 774));
        assertEquals(-1, wanted("Survival 1.21.1: 32 players"));
        assertEquals(-1, wanted("You have been banned. You must appeal"));
        assertEquals(-1, wanted("Please use 26.4.1"));
    }

    private static int wanted(String said, Integer... refused) {
        return ServerVersion.wanted(KNOWN, said, refused.length == 0 ? Set.of(OWN) : Set.of(refused))
                .orElse(-1);
    }

    @Test
    void aSilentServerIsAskedTwice() {
        assertEquals(OWN, ServerVersion.find(KNOWN, OWN, number -> {
            asked.add(number);
            return null;
        }));
        assertEquals(2, asked.size());
    }

    @Test
    void onlyAWholeAnswerCounts() {
        assertEquals(
                new Answer(47, "1.8.8"), ServerVersion.parse("{\"version\":{\"name\":\"1.8.8\",\"protocol\":47}}"));
        assertEquals(new Answer(47, ""), ServerVersion.parse("{\"version\":{\"name\":{},\"protocol\":47}}"));
        for (String bad : List.of("", "[]", "{}", "{\"version\":3}", "{\"version\":{\"protocol\":{}}}", "{")) {
            assertNull(ServerVersion.parse(bad), bad);
        }
    }
}
