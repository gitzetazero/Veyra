// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

/** What falls from the sky. None of it is kept anywhere: where each thing is comes from its number and the time. */
public final class Weather extends Visual {
    private static final float ROOM = 26;
    private static final float DOME = 72;

    private final Choice style = has(new Choice("weather", "meteors", "stardust", "rain", "snow", "clear"));
    private final Tint tint = has(new Tint(1));
    private final Level amount = has(Level.percent("amount"));
    private final Toggle instead = has(new Toggle("instead", true));

    public Weather() {
        super("weather", Icon.WEATHER, Category.WORLD);
    }

    /** Whether the game's own rain and snow are left out. */
    public boolean instead() {
        return on() && (instead.on() || style.index() == 4);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        canvas.rect(x, y, width, height, 0xFF10131E, 0xFF232A40);
        float now = Visuals.now();
        int kind = style.index();
        for (int i = 0; i < 34 && kind != 4; i++) {
            float a = Mth.frac(i * 0.7548777F);
            float b = Mth.frac(i * 0.5698403F);
            int color = tint.at(b);
            if (kind == 0) {
                if (i > 6) {
                    break;
                }
                float gone = Mth.frac(now * (0.28F + 0.12F * b) + a);
                float at = x + width * (a * 1.3F - 0.3F + gone * 0.5F);
                float down = y + height * (b * 0.6F - 0.2F + gone * 0.62F);
                float long_ = width * 0.22F;
                float wide = canvas.px(3);
                int seen = Glow.fade(color, 2.2F * Mth.sin(gone * Mth.PI));
                Glow.show(
                        canvas,
                        Glow.Shape.STREAK,
                        at,
                        down + wide,
                        at + long_,
                        down + long_ * 0.55F + wide,
                        at + long_,
                        down + long_ * 0.55F - wide,
                        at,
                        down - wide,
                        0,
                        seen,
                        seen,
                        seen,
                        seen);
                continue;
            }
            float speed = kind == 2 ? 1.9F : kind == 3 ? 0.22F : 0.09F;
            float down = Mth.frac(b + now * speed * (0.7F + 0.6F * a));
            float at = Mth.frac(a + (kind == 2 ? 0 : 0.02F * Mth.sin(now + i)));
            float wide = canvas.px(kind == 2 ? 2 : 6);
            float tall = canvas.px(kind == 2 ? 26 : 6);
            Glow.show(
                    canvas,
                    kind == 1 ? Glow.Shape.SPARKLE : kind == 2 ? Glow.Shape.RIBBON : Glow.Shape.DISC,
                    x + at * width - wide,
                    y + down * height - tall,
                    2 * wide,
                    2 * tall,
                    0,
                    Glow.fade(color, 0.9F),
                    Glow.fade(color, 0.9F));
        }
    }

    @Override
    void draw(Glow glow, View view) {
        ClientLevel level = view.client().level;
        if (level == null || !level.dimensionType().hasSkyLight()) {
            return;
        }
        switch (style.index()) {
            case 0 -> meteors(glow, view);
            case 1 -> fall(glow, view, level, Glow.Shape.SPARKLE, 420, 0.7F, 0.16F, 0.9F);
            case 2 -> rain(glow, view, level);
            case 3 -> fall(glow, view, level, Glow.Shape.DISC, 900, 1.5F, 0.085F, 0.6F);
            default -> {}
        }
    }

    private void meteors(Glow glow, View view) {
        int count = Math.round(40 * amount.part());
        for (int i = 0; i < count; i++) {
            float lap = 2.4F + 3.2F * Mth.frac(i * 0.618034F);
            float time = view.now() / lap + i * 0.377F;
            int turn = Mth.floor(time);
            float gone = (time - turn) * lap / 1.6F;
            if (gone >= 1) {
                continue;
            }
            float a = View.part(turn * 0.7548777F + i * 0.213F);
            float b = View.part(turn * 0.5698403F + i * 0.471F);
            float c = View.part(turn * 0.4385790F + i * 0.733F);
            float around = Mth.TWO_PI * a;
            float up = 0.18F + 0.6F * b;
            float x = DOME * Mth.cos(around) * Mth.cos(up);
            float y = DOME * Mth.sin(up);
            float z = DOME * Mth.sin(around) * Mth.cos(up);
            float dx = 30 + 12 * c;
            float dy = -17 - 8 * b;
            float dz = 14 * (c - 0.3F);
            float much = Mth.sin(gone * Mth.PI);
            float tail = 0.34F * (0.3F + much);
            view.streak(
                    glow,
                    Glow.Shape.STREAK,
                    x + dx * (gone - tail),
                    y + dy * (gone - tail),
                    z + dz * (gone - tail),
                    dx * tail,
                    dy * tail,
                    dz * tail,
                    0.55F + 0.4F * c,
                    0,
                    Glow.fade(tint.at(1), 2.4F * much),
                    Glow.fade(tint.at(0), 2.4F * much));
        }
    }

    private void fall(
            Glow glow, View view, ClientLevel level, Glow.Shape shape, int most, float speed, float big, float sway) {
        int count = Math.round(most * amount.part());
        float now = view.now();
        for (int i = 0; i < count; i++) {
            float a = View.part(i * 0.7548777F + 0.13F);
            float b = View.part(i * 0.5698403F + 0.57F);
            float c = View.part(i * 0.4385790F + 0.91F);
            float x = View.near(a * ROOM + sway * Mth.sin(now * 0.7F + 9 * b), view.x(), ROOM);
            float y = View.near(b * ROOM - speed * now * (0.7F + 0.6F * c), view.y(), ROOM);
            float z = View.near(c * ROOM + sway * Mth.cos(now * 0.6F + 7 * a), view.z(), ROOM);
            float away = Mth.sqrt(x * x + y * y + z * z) / (ROOM / 2);
            if (away >= 1 || away < 0.05F || covered(level, view, x, y, z)) {
                continue;
            }
            float beat = shape == Glow.Shape.SPARKLE ? 0.5F + 0.5F * Mth.sin(now * (1.5F + 2 * b) + 40 * a) : 1;
            float seen = Math.min(1, (1 - away) * 4) * Math.min(1, (away - 0.05F) * 9) * beat;
            view.facing(glow, shape, x, y, z, big * (0.6F + 0.8F * c), 0, Glow.fade(tint.at(b), seen));
        }
    }

    private void rain(Glow glow, View view, ClientLevel level) {
        int count = Math.round(520 * amount.part());
        float now = view.now();
        for (int i = 0; i < count; i++) {
            float a = View.part(i * 0.7548777F + 0.13F);
            float b = View.part(i * 0.5698403F + 0.57F);
            float c = View.part(i * 0.4385790F + 0.91F);
            float x = View.near(a * ROOM, view.x(), ROOM);
            float y = View.near(b * ROOM - now * (15 + 5 * c), view.y(), ROOM);
            float z = View.near(c * ROOM, view.z(), ROOM);
            float away = Mth.sqrt(x * x + z * z) / (ROOM / 2);
            if (away >= 1 || away < 0.04F || covered(level, view, x, y, z)) {
                continue;
            }
            float seen = 0.55F * Math.min(1, (1 - away) * 3);
            int color = Glow.fade(tint.at(b), seen);
            view.streak(glow, Glow.Shape.STREAK, x, y + 1.1F, z, 0, -1.1F, 0, 0.034F, 0, color, color);
        }
        // Where the drops end.
        for (int i = 0; i < count / 7; i++) {
            float time = now * 1.9F + i * 0.618034F;
            int turn = Mth.floor(time);
            float x = View.near(View.part(turn * 0.7548777F + i * 0.213F) * ROOM, view.x(), ROOM);
            float z = View.near(View.part(turn * 0.5698403F + i * 0.471F) * ROOM, view.z(), ROOM);
            float y = view.y(
                    level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x + view.x()), Mth.floor(z + view.z())));
            float gone = time - turn;
            glow.ground(Glow.Shape.RIPPLE, x, y + 0.02F, z, 0.30F, gone, Glow.fade(tint.at(0.3F), 1.2F * (1 - gone)));
        }
    }

    private static boolean covered(ClientLevel level, View view, float x, float y, float z) {
        return y + view.y()
                < level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x + view.x()), Mth.floor(z + view.z()));
    }
}
