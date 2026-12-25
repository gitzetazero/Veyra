// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.platform.NativeImage;
import dev.veyra.core.VeyraClient;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Images that VEYRA paints itself, or that the player brings, where the game can draw them. */
public final class Paint {
    private static final Map<Identifier, TextureResources> KEPT = new HashMap<>();

    private Paint() {}

    /** Keeps an image under a name, in the place of the one that was there. The image is closed. */
    public static Identifier put(String name, NativeImage image) {
        Identifier id = VeyraClient.id("painted/" + name);
        try (image) {
            TextureResources next = TextureResources.from2dImage(id::toString, image);
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(next));
            TextureResources old = KEPT.put(id, next);
            if (old != null) {
                old.close();
            }
        }
        return id;
    }

    public static @Nullable NativeImage read(Path file) {
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file)) {
            return NativeImage.read(in);
        } catch (IOException err) {
            VeyraClient.LOG.warn("The image {} could not be read", file.getFileName(), err);
            return null;
        }
    }
}
