// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import com.mojang.blaze3d.platform.NativeImage;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Picture;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.visual.Paint;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/** A cape for the player, painted here or brought by them. It moves as the game's own ones. */
public final class Cape extends Module {
    /** The game's capes are 64 by 32. These have more in the same place. */
    private static final int FINE = 8;

    private static final int WIDE = 10 * FINE;
    private static final int HIGH = 16 * FINE;
    private static final int OWN = 6;

    private final Choice design =
            has(new Choice("cape", "aurora", "dusk", "stars", "waves", "circuit", "veyra", "own"));
    private final Tint tint = has(new Tint(0));
    private final Picture picture = has(new Picture("picture", "cape"));
    private long painted = -1;
    private ClientAsset.@Nullable Texture texture;

    public Cape() {
        super("cape", Icon.CAPE, Category.BODY);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        Person.live(canvas, x, y, width, height, 0.82F, 202, this);
    }

    void dress(AvatarRenderState state) {
        // What goes through every colour is painted again a few times in every lap.
        int moment = tint.index() == Tint.RAINBOW ? tint.at(0) & 0xE0E0E0 : 0;
        long wanted = ((long) design.index() << 56)
                ^ ((long) tint.index() << 48)
                ^ ((long) (tint.hue() * 255) << 36)
                ^ ((long) picture.version() << 26)
                ^ moment;
        if (wanted != painted) {
            painted = wanted;
            texture = paint();
        }
        if (texture != null) {
            PlayerSkin skin = state.skin;
            state.skin = new PlayerSkin(skin.body(), texture, texture, skin.model(), skin.secure());
            state.showCape = true;
        }
    }

    private ClientAsset.@Nullable Texture paint() {
        NativeImage own = design.index() == OWN ? Paint.read(picture.file()) : null;
        if (design.index() == OWN && own == null) {
            return null;
        }
        NativeImage image = new NativeImage(64 * FINE, 32 * FINE, true);
        try (own) {
            int edge = Colors.mix(0xFF0A0E14, tint.at(1), 0.35F);
            for (int y = 0; y < 32 * FINE; y++) {
                for (int x = 0; x < 64 * FINE; x++) {
                    image.setPixel(x, y, edge);
                }
            }
            for (int y = 0; y < HIGH; y++) {
                for (int x = 0; x < WIDE; x++) {
                    float u = (x + 0.5F) / WIDE;
                    float v = (y + 0.5F) / HIGH;
                    int color = own == null ? at(u, v) : from(own, u, v, edge);
                    image.setPixel(FINE + x, FINE + y, color);
                    // The inside is darker.
                    image.setPixel(12 * FINE + x, FINE + y, Colors.mix(color, 0xFF05080C, 0.55F));
                }
            }
            // Where the game looks for wings.
            for (int y = 0; y < 22 * FINE; y++) {
                for (int x = 22 * FINE; x < 46 * FINE; x++) {
                    float u = Mth.frac((x - 22F * FINE) / WIDE);
                    float v = Math.min(0.999F, y / (22F * FINE));
                    image.setPixel(x, y, own == null ? at(u, v) : from(own, u, v, edge));
                }
            }
        }
        Identifier id = Paint.put("cape", image);
        return new ClientAsset.ResourceTexture(id, id);
    }

    private static int from(NativeImage own, float u, float v, int under) {
        // It fills the cape without being stretched.
        float shape = (float) own.getWidth() / own.getHeight();
        float cape = (float) WIDE / HIGH;
        if (shape > cape) {
            u = 0.5F + (u - 0.5F) * cape / shape;
        } else {
            v = 0.5F + (v - 0.5F) * shape / cape;
        }
        int color = own.getPixel((int) (u * own.getWidth()), (int) (v * own.getHeight()));
        return Colors.mix(under, 0xFF000000 | color, (color >>> 24) / 255F);
    }

    private int at(float u, float v) {
        return switch (design.index()) {
            case 0 -> aurora(u, v);
            case 1 -> dusk(u, v);
            case 2 -> stars(u, v);
            case 3 -> waves(u, v);
            case 4 -> circuit(u, v);
            default -> mark(u, v);
        };
    }

    private int aurora(float u, float v) {
        int color = Colors.mix(0xFF070B14, 0xFF101A2C, v);
        for (int i = 0; i < 3; i++) {
            float at = 0.24F + 0.20F * i + 0.07F * Mth.sin(u * 7 + i * 2.1F) + 0.03F * Mth.sin(u * 17 + i);
            float under = v - at;
            float light = under < 0 ? (float) Math.exp(under * 26) : (float) Math.exp(-under * (5.5F + i));
            light *= 0.62F + 0.38F * Mth.sin(u * 40 + 5 * Mth.sin(u * 9 + i));
            color = Colors.mix(color, tint.at(0.15F + 0.4F * i), Math.clamp(light * 0.85F, 0, 1));
        }
        return spark(color, u, v, 0.9965F, 0.7F * (1 - v));
    }

    private int dusk(float u, float v) {
        int color = Colors.mix(0xFF0C0F1C, Colors.mix(0xFF1B1430, tint.at(1), 0.45F), Math.min(1, v * 1.6F));
        float dx = (u - 0.5F) * WIDE / HIGH;
        float dy = v - 0.55F;
        float away = (float) Math.sqrt(dx * dx + dy * dy);
        if (away < 0.215F && v < 0.68F) {
            // The sun has open lines, wider near the water.
            float line = Mth.frac((v - 0.34F) * 13);
            boolean cut = v > 0.46F && line < (v - 0.44F) * 2.1F;
            if (!cut) {
                return tint.at((v - 0.33F) / 0.35F);
            }
        }
        color = Colors.mix(color, tint.at(0.5F), Math.clamp(0.55F * (float) Math.exp(-7 * away), 0, 1));
        if (v > 0.68F) {
            float ripple = Mth.sin((v - 0.68F) * 90) * 0.5F + 0.5F;
            float path = (float) Math.exp(-Math.abs(u - 0.5F - 0.03F * Mth.sin(v * 70)) * 7);
            color = Colors.mix(0xFF080B14, tint.at(0.7F), ripple * path * 0.8F);
        }
        return color;
    }

    private int stars(float u, float v) {
        int color = Colors.mix(0xFF0A0E1C, Colors.mix(0xFF0A0E1C, tint.at(1), 0.45F), v);
        float cloud = 0.5F + 0.25F * Mth.sin(u * 6 + 4 * v) + 0.25F * Mth.sin(v * 11 - 5 * u + 2 * Mth.sin(u * 8));
        color = Colors.mix(color, tint.at(0.6F), 0.30F * cloud * cloud);
        color = spark(color, u, v, 0.985F, 1);
        // A moon that is almost new.
        float mx = (u - 0.60F) * WIDE / HIGH;
        float my = v - 0.26F;
        float outer = (float) Math.sqrt(mx * mx + my * my);
        float inner = (float) Math.sqrt((mx + 0.055F) * (mx + 0.055F) + (my - 0.02F) * (my - 0.02F));
        if (outer < 0.13F && inner > 0.115F) {
            return Colors.mix(tint.at(0), 0xFFFFFFFF, 0.55F);
        }
        return Colors.mix(color, tint.at(0), 0.35F * (float) Math.exp(-11 * outer));
    }

    /** Scales as those of the sea in old prints. */
    private int waves(float u, float v) {
        float size = 0.25F;
        float best = 9;
        float row = v * HIGH / WIDE / (size / 2);
        for (int i = (int) row + 2; i >= (int) row - 2; i--) {
            float cx = (Mth.floor(u / size - (i & 1) * 0.5F) + 0.5F + (i & 1) * 0.5F) * size;
            float cy = i * size / 2 + size / 2;
            float dx = u - cx;
            float dy = v * HIGH / WIDE - cy;
            float away = (float) Math.sqrt(dx * dx + dy * dy) / (size / 2);
            if (away <= 1.02F && dy <= 0.001F) {
                best = away;
                break;
            }
        }
        float ring = Math.abs(Mth.frac(best * 3 + 0.5F) - 0.5F);
        int deep = Colors.mix(0xFF0B1220, tint.at(1), 0.25F + 0.45F * v);
        return ring < 0.17F ? Colors.mix(tint.at(0), tint.at(1), v * 0.7F) : deep;
    }

    private int circuit(float u, float v) {
        int color = Colors.mix(0xFF080C12, 0xFF101720, v);
        float light = 0;
        for (int i = 0; i < 7; i++) {
            // Each line goes down, turns once and ends in a dot.
            float from = 0.08F + 0.14F * i;
            float to = from + ((i * 5 + 2) % 7 - 3) * 0.045F;
            float bend = 0.18F + 0.09F * ((i * 3) % 5);
            float end = 0.62F + 0.05F * ((i * 4) % 7);
            float slope = Math.abs(to - from) * WIDE / HIGH;
            float x =
                    v < bend ? from : v > bend + slope ? to : Mth.lerp((v - bend) / Math.max(slope, 0.001F), from, to);
            float off = Math.abs(u - x);
            if (v < end) {
                light = Math.max(light, off < 0.013F ? 1 : 0.42F * (float) Math.exp(-off * 34));
            }
            float dy = (v - end) * HIGH / WIDE;
            float dot = (float) Math.sqrt((u - to) * (u - to) + dy * dy);
            light = Math.max(light, dot < 0.036F && dot > 0.016F ? 1 : 0.4F * (float) Math.exp(-dot * 26));
        }
        return Colors.mix(color, tint.at(v), light);
    }

    /** The two halves of the logo over a night. */
    private int mark(float u, float v) {
        float x = (u - 0.5F) * 34 + 16;
        float y = (v - 0.44F) * 34 * HIGH / WIDE + 16.5F;
        if (y > 6 && y < 27) {
            float down = (y - 6) / 21;
            float left = 2.5F + 9.9F * down;
            if (x > left && x < Math.min(left + 8.6F - down, 11.1F + 8.9F * down)) {
                return 0xFFF2F5F8;
            }
            float right = 29.5F - 9.5F * down;
            float inner = y < 17.2F ? 20.9F - 5.05F * (y - 6) / 11.2F : 15.85F + 4.15F * (y - 17.2F) / 9.8F;
            if (x > inner && x < right) {
                return Colors.mix(tint.at(0), tint.at(1), down);
            }
        }
        int color = Colors.mix(0xFF0B0F15, Colors.mix(0xFF0B0F15, tint.at(1), 0.5F), v * v);
        return spark(color, u, v, 0.997F, 0.4F);
    }

    /** A star here and there. */
    private static int spark(int color, float u, float v, float few, float strong) {
        int px = (int) (u * WIDE) / 2;
        int py = (int) (v * HIGH) / 2;
        float chance = Mth.frac(Mth.sin(px * 12.99F + py * 78.23F) * 43758.547F);
        return chance > few ? Colors.mix(color, 0xFFFFFFFF, strong * (0.4F + 0.6F * Mth.frac(chance * 977))) : color;
    }
}
