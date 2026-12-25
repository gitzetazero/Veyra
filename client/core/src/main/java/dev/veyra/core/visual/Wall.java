// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.platform.NativeImage;
import dev.veyra.core.option.Picture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** An image of the player's own, ready to be drawn. */
final class Wall {
    private final Picture picture;
    private final String name;
    private int read = -1;
    private @Nullable Identifier id;
    private int width;
    private int height;

    Wall(Picture picture, String name) {
        this.picture = picture;
        this.name = name;
    }

    @Nullable
    Identifier id() {
        if (read != picture.version()) {
            read = picture.version();
            NativeImage image = Paint.read(picture.file());
            id = null;
            if (image != null) {
                width = image.getWidth();
                height = image.getHeight();
                id = Paint.put(name, image);
            }
        }
        return id;
    }

    int width() {
        return width;
    }

    int height() {
        return height;
    }
}
