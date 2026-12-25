// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The colour that creatures and players take when they are hurt. */
public final class HurtTint extends Module {
    /** How much it covers, the same as the game's red. */
    private static final int STRONG = 0xB2000000;

    private static final int SIDE = 16;
    private static final int COPY_TO_AND_READ = 5;

    private final Tint tint = has(new Tint(2));
    private @Nullable GpuTexture texture;
    private @Nullable GpuTextureView view;
    private int painted;

    public HurtTint() {
        super("hurt", Icon.HURT, Category.HITS);
    }

    /** The game keeps the colour in a small picture. This is VEYRA's, painted again only when the colour is another. */
    void paint() {
        int color = STRONG | tint.at(0.5F) & 0xFFFFFF;
        if (!on() || color == painted) {
            return;
        }
        painted = color;
        GpuDevice device = RenderSystem.getDevice();
        if (texture == null) {
            texture = device.createTexture(
                    () -> "VEYRA hurt colour", COPY_TO_AND_READ, GpuFormat.RGBA8_UNORM, SIDE, SIDE, 1, 1);
            view = device.createTextureView(texture);
        }
        try (NativeImage pixels = new NativeImage(SIDE, SIDE, false)) {
            for (int y = 0; y < SIDE; y++) {
                for (int x = 0; x < SIDE; x++) {
                    // The lower half is the white of what is about to explode, as in `OverlayTexture`.
                    pixels.setPixel(x, y, y < SIDE / 2 ? color : ARGB.white((int) ((1 - x / 15F * 0.75F) * 255)));
                }
            }
            pixels.writeToGpuTexture(device.createCommandEncoder(), texture);
        }
    }

    public GpuTextureView view(GpuTextureView usual) {
        return on() && view != null ? view : usual;
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float moment = Mth.frac(Visuals.now() * 0.8F);
        Person.stand(canvas, x + width / 2, y + height * 1.35F, height * 1.15F, 18);
        if (moment < 0.5F) {
            canvas.rect(x, y, width, height, 0x66000000 | tint.at(0.5F) & 0xFFFFFF);
        }
    }
}
