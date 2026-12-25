// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.link;

import com.mojang.blaze3d.platform.NativeImage;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.visual.Paint;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** The pictures that the launcher sends, as text. */
final class Images {
    private static final String ADDRESS = "data:image/png;base64,";

    /** What each one was made of, because most of them come again. */
    private static final Map<String, String> KNOWN = new HashMap<>();

    private Images() {}

    /** A name that textures can have. */
    static String name(String any) {
        return any.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_");
    }

    static @Nullable NativeImage read(String text) {
        String data = text.startsWith(ADDRESS) ? text.substring(ADDRESS.length()) : text;
        if (data.isEmpty()) {
            return null;
        }
        try {
            return NativeImage.read(Base64.getDecoder().decode(data));
        } catch (IOException | IllegalArgumentException err) {
            VeyraClient.LOG.warn("The launcher sent an image that is not one", err);
            return null;
        }
    }

    static @Nullable Identifier put(String name, String text) {
        if (text.isEmpty() || !text.equals(KNOWN.get(name))) {
            NativeImage image = read(text);
            if (image == null) {
                return null;
            }
            KNOWN.put(name, text);
            return Paint.put("link/" + name, image);
        }
        return VeyraClient.id("painted/link/" + name);
    }
}
