// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Type;
import java.util.Locale;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

/** What is left before a TNT that the player sees goes off, and a ring that closes on it. */
public final class Fuse extends Visual {
    private static final int LONG = 80;
    private static final int CALM = 0xFF9BE8A0;
    private static final int SOON = 0xFFFFC857;
    private static final int NOW = 0xFFFF5A5A;
    private static final Vec3 ABOVE = new Vec3(0, 0.85, 0);

    private final Toggle number = has(new Toggle("number", true));
    private final Toggle ring = has(new Toggle("ring", true));
    private final Tint tint = has(new Tint(4));
    private final Label shown = new Label(Type.TITLE);

    public Fuse() {
        super("fuse", Icon.FUSE, Category.COMBAT);
    }

    private static int color(float ticks) {
        float left = Math.clamp(ticks / LONG, 0, 1);
        return left > 0.5F ? Colors.mix(SOON, CALM, left * 2 - 1) : Colors.mix(NOW, SOON, left * 2);
    }

    private static String text(float ticks) {
        return String.format(Locale.ROOT, "%.1f", Math.max(0, ticks) / 20);
    }

    public void label(TntRenderState state, PoseStack pose, SubmitNodeCollector to, CameraRenderState camera) {
        if (number.on()) {
            float left = state.fuseRemainingInTicks;
            Component text = Component.literal(text(left)).withStyle(Style.EMPTY.withColor(color(left) & 0xFFFFFF));
            to.submitNameTag(pose, ABOVE, 0, text, false, LightCoordsUtil.pack(15, 15), camera);
        }
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float left = LONG * (1 - Mth.frac(Visuals.now() / 4));
        float middle = x + width / 2F;
        if (ring.on()) {
            float wide = canvas.px(26) + canvas.px(70) * left / LONG;
            Glow.show(
                    canvas,
                    Glow.Shape.RING,
                    middle - wide,
                    y + height * 0.66F - wide * 0.36F,
                    2 * wide,
                    2 * wide * 0.36F,
                    0,
                    tint.at(0),
                    tint.at(1));
        }
        if (number.on()) {
            shown.set(text(left));
            canvas.text(shown, (int) middle - shown.width(canvas.unit()) / 2, y + height * 2 / 5, color(left));
        }
    }

    @Override
    void draw(Glow glow, View view) {
        if (!ring.on() || view.client().level == null) {
            return;
        }
        for (var entity : view.client().level.entitiesForRendering()) {
            if (entity instanceof PrimedTnt tnt && tnt.distanceToSqr(view.x(), view.y(), view.z()) < 48 * 48) {
                float left = Math.clamp((tnt.getFuse() - view.partial() + 1) / LONG, 0, 1);
                float x = view.x(Mth.lerp(view.partial(), tnt.xo, tnt.getX()));
                float y = view.y(Mth.lerp(view.partial(), tnt.yo, tnt.getY())) + 0.04F;
                float z = view.z(Mth.lerp(view.partial(), tnt.zo, tnt.getZ()));
                glow.ground(Glow.Shape.RING, x, y, z, 0.7F + 1.9F * left, 0, tint.at(left));
                glow.ground(Glow.Shape.DISC, x, y, z, 1.4F, 0, Glow.fade(tint.at(1 - left), 0.6F * (1 - left)));
            }
        }
    }
}
