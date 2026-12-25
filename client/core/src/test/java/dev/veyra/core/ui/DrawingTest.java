// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DrawingTest {
    @Test
    void everyTextHasItsFontInEveryScale() {
        for (float unit : Scale.STEPS) {
            for (Type type : Type.values()) {
                String file = "/assets/veyra/font/" + type.font(unit) + ".json";
                assertNotNull(getClass().getResource(file), file);
            }
        }
    }

    @Test
    void theScaleFollowsTheGameAndFits() {
        assertEquals(1, Scale.of(2, 720));
        assertEquals(1.5F, Scale.of(4, 1080));
        assertEquals(1, Scale.of(2, 1080));
        assertEquals(2, Scale.of(5, 1440));
        assertEquals(3, Scale.of(8, 2160));
        assertEquals(0.75F, Scale.of(2, 480));
    }

    @Test
    void everyIconDrawsSomethingInsideItsBox() {
        for (Icon icon : Icon.values()) {
            Mask mask = icon.draw(2);
            float covered = 0;
            for (float cover : mask.cover()) {
                assertTrue(cover >= 0 && cover <= 1.001F, icon.name());
                covered += cover;
            }
            float part = covered / mask.cover().length;
            assertTrue(part > 0.05F && part < 0.6F, icon + " covers " + part);
        }
    }

    /** A shape that is not in the image closes the game when it is drawn. */
    @Test
    void everyCornerThatIsDrawnExists() throws IOException {
        Pattern round = Pattern.compile(
                "\\.(round|ring)\\((?:[^;]*?,\\s*)(\\d+),\\s*(?:Colors|Glow|one|two|body|edge|color|0x)");
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Matcher found = round.matcher(Files.readString(file));
                while (found.find()) {
                    int radius = Integer.parseInt(found.group(2));
                    int[] all = found.group(1).equals("ring") ? Atlas.EDGES : Atlas.RADII;
                    assertTrue(IntStream.of(all).anyMatch(one -> one == radius), file + ": " + radius);
                }
            }
        }
    }

    @Test
    void everyShapeFitsInTheImage() {
        for (float unit : Scale.STEPS) {
            Atlas.Shelf shelf = new Atlas.Shelf(Atlas.side(unit));
            for (int radius : Atlas.RADII) {
                shelf.place(2 * Math.round(radius * unit));
            }
            for (int radius : Atlas.EDGES) {
                shelf.place(2 * Math.round(radius * unit));
                shelf.place(2 * Math.round(radius * unit));
            }
            for (Icon icon : Icon.values()) {
                shelf.place(Math.round(icon.side * unit));
            }
        }
    }

    @Test
    void anArcGoesTheWayItIsAsked() {
        List<float[]> half = dev.veyra.core.ui.Path.parse("M0 0a5 5 0 0 1 10 0").getFirst();
        float[] middle = half.get(half.size() / 2);
        assertEquals(5, middle[0], 0.01F);
        assertEquals(-5, middle[1], 0.01F);
    }

    @Test
    void theSpringEndsWhereItShould() {
        assertEquals(0, Motion.spring(0));
        assertEquals(1, Motion.spring(1));
        assertTrue(Motion.spring(0.42F) > 1);
    }

    @Test
    void otherAlphabetsUseTheFontOfTheGame() {
        assertTrue("Visión nocturna − 1:12".codePoints().allMatch(Label::hasLetter));
        assertTrue("Скорость".codePoints().noneMatch(Label::hasLetter));
    }
}
