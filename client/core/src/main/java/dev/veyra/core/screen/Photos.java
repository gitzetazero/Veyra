// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.Preset;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.visual.Paint;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * The pictures of the presets. They are read away from the game's own work, only once they are going to be seen, and
 * forgotten when the screen closes.
 */
final class Photos {
    /** How many there are of each preset. */
    static final int COUNT = 3;

    /** Up to here, in pixels, half of the picture is enough. */
    private static final int HALF = 520;

    private final Map<String, Photo> kept = new HashMap<>();
    private boolean closed;

    /** One picture, that comes in little by little once it has been read. */
    private static final class Photo {
        private @Nullable Identifier id;
        private int width;
        private int height;
        private final Motion seen = new Motion(320, false);
    }

    /**
     * Fills a rectangle with a picture, cut where it does not fit.
     *
     * @param near how much closer than needed it is, from 1
     */
    void draw(Canvas canvas, Preset preset, int which, int x, int y, int width, int height, float near, float seen) {
        boolean half = width <= HALF;
        String name = preset.id() + "/" + which + (half ? "_half" : "");
        Photo photo = kept.computeIfAbsent(name, key -> read(key, preset.id() + "/" + which, half));
        if (photo.id == null || seen <= 0 || width <= 0 || height <= 0) {
            return;
        }
        photo.seen.go(true);
        float scale = Math.max((float) width / photo.width, (float) height / photo.height) * near;
        int wide = Math.round(photo.width * scale);
        int high = Math.round(photo.height * scale);
        int color = canvas.seen(Math.round(255 * seen * photo.seen.smooth()) << 24 | 0xFFFFFF);
        canvas.graphics()
                .blit(
                        GuiPipeline.TEXTURED,
                        photo.id,
                        x,
                        y,
                        (wide - width) / 2F,
                        (high - height) / 2F,
                        width,
                        height,
                        wide,
                        high,
                        color);
    }

    private Photo read(String name, String file, boolean half) {
        Photo photo = new Photo();
        CompletableFuture.supplyAsync(() -> load(file, half), Util.backgroundExecutor())
                .thenAcceptAsync(
                        image -> {
                            if (image == null || closed) {
                                if (image != null) {
                                    image.close();
                                }
                                return;
                            }
                            photo.width = image.getWidth();
                            photo.height = image.getHeight();
                            photo.id = Paint.put(
                                    "photos/" + name,
                                    image,
                                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                        },
                        net.minecraft.client.Minecraft.getInstance());
        return photo;
    }

    private static @Nullable NativeImage load(String file, boolean half) {
        ByteBuffer bytes = null;
        try (InputStream in = Photos.class.getResourceAsStream("/assets/veyra/photos/" + file + ".jpg");
                MemoryStack stack = MemoryStack.stackPush()) {
            if (in == null) {
                return null;
            }
            byte[] all = in.readAllBytes();
            bytes = MemoryUtil.memAlloc(all.length).put(all).flip();
            var width = stack.mallocInt(1);
            var height = stack.mallocInt(1);
            ByteBuffer pixels = STBImage.stbi_load_from_memory(bytes, width, height, stack.mallocInt(1), 4);
            if (pixels == null) {
                VeyraClient.LOG.warn("The picture {} could not be read: {}", file, STBImage.stbi_failure_reason());
                return null;
            }
            NativeImage image = new NativeImage(
                    NativeImage.Format.RGBA, width.get(0), height.get(0), true, MemoryUtil.memAddress(pixels));
            return half ? half(image) : image;
        } catch (IOException err) {
            VeyraClient.LOG.warn("The picture {} could not be read", file, err);
            return null;
        } finally {
            MemoryUtil.memFree(bytes);
        }
    }

    /** Half as wide and high, each pixel made from four. The large one is closed. */
    private static NativeImage half(NativeImage large) {
        try (large) {
            int width = large.getWidth() / 2;
            int height = large.getHeight() / 2;
            NativeImage small = new NativeImage(width, height, false);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int one = large.getPixel(2 * x, 2 * y);
                    int two = large.getPixel(2 * x + 1, 2 * y);
                    int three = large.getPixel(2 * x, 2 * y + 1);
                    int four = large.getPixel(2 * x + 1, 2 * y + 1);
                    int color = 0xFF000000;
                    for (int part = 0; part < 24; part += 8) {
                        int sum = (one >> part & 255)
                                + (two >> part & 255)
                                + (three >> part & 255)
                                + (four >> part & 255);
                        color |= sum + 2 >> 2 << part;
                    }
                    small.setPixel(x, y, color);
                }
            }
            return small;
        }
    }

    void close() {
        closed = true;
        kept.forEach((name, photo) -> {
            if (photo.id != null) {
                Paint.drop("photos/" + name);
            }
        });
        kept.clear();
    }
}
