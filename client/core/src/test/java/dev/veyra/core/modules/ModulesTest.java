// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModulesTest {
    @Test
    void clicksAreForgottenAfterASecond() {
        Clicks.Counter counter = new Clicks.Counter();
        counter.add(0);
        counter.add(500);
        assertEquals(2, counter.count(999));
        assertEquals(1, counter.count(1000));
        assertEquals(0, counter.count(1500));
    }

    @Test
    void moreClicksThanFitLeaveTheLastOnes() {
        Clicks.Counter counter = new Clicks.Counter();
        for (int i = 0; i < 100; i++) {
            counter.add(i);
        }
        assertEquals(64, counter.count(100));
    }

    @Test
    void aModuleStaysByItsCorner() {
        Place place = Place.at(1100, 600, 100, 50, 1280, 720);
        assertEquals(new Place(true, true, 80, 70), place);
        assertEquals(1740, place.left(100, 1920));
        assertEquals(960, place.top(50, 1080));
    }

    @Test
    void aModuleNeverLeavesTheScreen() {
        Place place = Place.at(-50, 5000, 100, 50, 1280, 720);
        assertEquals(new Place(false, true, 0, 0), place);
        assertEquals(0, new Place(true, true, 900, 900).left(100, 800));
        assertEquals(0, new Place(false, false, 10, 10).left(1000, 800));
    }

    @Test
    void settingsAreTheSameAfterSavingThem(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("config/veyra.json");
        assertEquals(new Settings(List.of(), List.of(), Map.of(), Map.of()), Settings.read(file));
        Settings settings = new Settings(
                List.of("fps"),
                List.of("sky"),
                Map.of("fps", new Place(true, false, 3, 4)),
                Map.of("sky", Map.of("sky", new JsonPrimitive("nebula"), "light", new JsonPrimitive(110))));
        settings.write(file);
        assertEquals(settings, Settings.read(file));
    }

    @Test
    void settingsFromBeforeKeepWhatTheyHad(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("veyra.json");
        Files.writeString(file, "{\"on\": [\"fps\"], \"places\": {}}");
        assertEquals(new Settings(List.of("fps"), List.of(), Map.of(), Map.of()), Settings.read(file));
    }

    @Test
    void brokenSettingsAreAnError(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("veyra.json");
        Files.writeString(file, "{\"on\": [");
        assertThrows(IOException.class, () -> Settings.read(file));
    }
}
