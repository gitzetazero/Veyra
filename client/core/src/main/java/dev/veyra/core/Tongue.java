// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import com.google.gson.JsonObject;
import dev.veyra.core.link.Link;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.LanguageManager;

/**
 * The language of the game, which is also the one of the launcher. What is chosen in one of
 * them is told to the other at once.
 */
public final class Tongue {
    /** The variant that VEYRA itself is written in, for the others of the same language. */
    private static final String SPANISH = "es_es";

    private Tongue() {}

    /** Changes every word here and in the launcher. */
    public static void choose(String code) {
        if (change(code)) {
            JsonObject said = Link.of("language");
            said.addProperty("code", code);
            Link.say(said);
        }
    }

    /** The launcher has another language now. */
    public static void follow(String code) {
        if (change(code)) {
            // What is open has measured its words.
            Minecraft.getInstance().resizeGui();
        }
    }

    /**
     * Changes every word at once. Only the words are read again, not the pictures and the models as the game does, so
     * there is nothing to wait for.
     */
    private static boolean change(String code) {
        Minecraft client = Minecraft.getInstance();
        LanguageManager languages = client.getLanguageManager();
        if (code.equals(languages.getSelected()) || languages.getLanguage(code) == null) {
            return false;
        }
        languages.setSelected(code);
        client.options.languageCode = code;
        languages.onResourceManagerReload(client.getResourceManager());
        client.options.save();
        client.updateTitle();
        return true;
    }

    /** The languages to read, one over another, with the words of VEYRA for every kind of Spanish. */
    public static List<String> stack(List<String> codes) {
        String last = codes.getLast();
        if (!last.startsWith("es_") || last.equals(SPANISH)) {
            return codes;
        }
        List<String> more = new ArrayList<>(codes);
        more.add(more.size() - 1, SPANISH);
        return more;
    }
}
