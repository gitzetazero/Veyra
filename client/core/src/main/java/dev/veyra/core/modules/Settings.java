// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

/** What the player has chosen, as it is kept in `config/veyra.json`. */
record Settings(List<String> on, Map<String, Place> places) {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    Settings {
        on = on == null ? List.of() : on;
        places = places == null ? Map.of() : places;
    }

    static Settings read(Path file) throws IOException {
        if (!Files.exists(file)) {
            return new Settings(null, null);
        }
        try {
            Settings settings = GSON.fromJson(Files.readString(file), Settings.class);
            return settings == null ? new Settings(null, null) : settings;
        } catch (JsonParseException err) {
            throw new IOException(err);
        }
    }

    /** Writes another file first, so that a power cut never leaves half of it. */
    void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path next = file.resolveSibling(file.getFileName() + ".new");
        Files.writeString(next, GSON.toJson(this));
        Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
