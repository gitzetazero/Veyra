// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.option.Option;
import dev.veyra.core.option.Picture;
import dev.veyra.core.option.Tint;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/** Visual modules that go well together, each group with its name and its pictures. */
public final class Presets {
    /** What each player has as they like it, whatever the game looks like. A preset leaves it alone unless it names it. */
    private static final Set<String> PERSONAL = Set.of(
            "hand",
            "old_block",
            "looks",
            "emotes",
            "chat",
            "windows",
            "quiet",
            "clean",
            "bright",
            "straight",
            "frames",
            "backdrop",
            "loot",
            "fuse",
            "focus",
            "blur",
            "pulse");

    private static @Nullable List<Preset> all;
    private static boolean read;
    private static @Nullable Settings before;

    private Presets() {}

    public static List<Preset> all() {
        if (all == null) {
            all = load();
        }
        return all;
    }

    private static List<Preset> load() {
        List<Preset> found = new ArrayList<>();
        try (InputStream in = Presets.class.getResourceAsStream("/assets/veyra/presets.json")) {
            if (in == null) {
                return List.of();
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            for (var preset : root.entrySet()) {
                Map<Module, Map<String, JsonElement>> modules = new LinkedHashMap<>();
                for (var chosen : preset.getValue().getAsJsonObject().entrySet()) {
                    Module module = find(chosen.getKey());
                    if (module != null) {
                        modules.put(module, options(module, chosen.getValue().getAsJsonObject()));
                    }
                }
                found.add(new Preset(preset.getKey(), modules));
            }
        } catch (IOException err) {
            VeyraClient.LOG.warn("The presets could not be read", err);
        }
        return List.copyOf(found);
    }

    private static @Nullable Module find(String id) {
        for (Module module : Modules.ALL) {
            if (module.id().equals(id)) {
                return module;
            }
        }
        VeyraClient.LOG.warn("A preset names {}, which is not a module", id);
        return null;
    }

    private static Map<String, JsonElement> options(Module module, JsonObject chosen) {
        Map<String, JsonElement> options = new LinkedHashMap<>();
        for (Option option : module.options()) {
            JsonElement value = chosen.get(option.id());
            if (value != null) {
                options.put(option.id(), option instanceof Tint ? Tint.named(value.getAsString()) : value);
            }
        }
        if (options.size() != chosen.size()) {
            VeyraClient.LOG.warn("A preset has an option that {} does not have", module.id());
        }
        return options;
    }

    /** Whether everything is as this preset left it. */
    public static boolean uses(Preset preset) {
        for (Module module : Modules.ALL) {
            Map<String, JsonElement> chosen = preset.modules().get(module);
            if (chosen == null) {
                if (module.on() && changes(module)) {
                    return false;
                }
                continue;
            }
            if (!module.on()) {
                return false;
            }
            for (Option option : module.options()) {
                JsonElement value = chosen.get(option.id());
                if (value != null && !value.equals(option.save())) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean changes(Module module) {
        return module.category().visual() && !PERSONAL.contains(module.id());
    }

    /** Changes what is seen to a preset. What the player had made themself can be had back with {@link #back}. */
    public static void use(Preset preset) {
        if (all().stream().noneMatch(Presets::uses)) {
            before = Modules.now();
            try {
                before.write(FabricLoader.getInstance()
                        .getConfigDir()
                        .resolve("veyra")
                        .resolve("before.json"));
            } catch (IOException err) {
                VeyraClient.LOG.warn("The settings before a preset could not be saved", err);
            }
            read = true;
        }
        for (Module module : Modules.ALL) {
            Map<String, JsonElement> chosen = preset.modules().get(module);
            if (chosen == null) {
                if (module.on() && changes(module)) {
                    module.turn(false);
                }
                continue;
            }
            for (Option option : module.options()) {
                if (option instanceof Picture) {
                    continue;
                }
                JsonElement value = chosen.get(option.id());
                if (value != null) {
                    option.load(value);
                } else {
                    option.reset();
                }
            }
            module.turn(true);
        }
        Modules.changed();
    }

    private static @Nullable Settings before() {
        if (!read) {
            read = true;
            try {
                Settings saved = Settings.read(FabricLoader.getInstance()
                        .getConfigDir()
                        .resolve("veyra")
                        .resolve("before.json"));
                before = saved.options().isEmpty() ? null : saved;
            } catch (IOException err) {
                VeyraClient.LOG.warn("The settings before a preset could not be read", err);
            }
        }
        return before;
    }

    /** Whether there is something to go back to. */
    public static boolean canGoBack() {
        return before() != null && all().stream().anyMatch(Presets::uses);
    }

    /** What the player had before the first preset. */
    public static void back() {
        Settings saved = before();
        if (saved != null) {
            Modules.take(saved);
            Modules.changed();
        }
    }
}
