// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import org.joml.Matrix4f;

/** What the player looks at is sharp and the rest is not. */
public final class Focus extends Live implements Lens.Painter {
    private static final Lens.Pass PASS = new Lens.Pass("focus", 2);
    private static final double FAR = 96;

    private final Level amount = has(Level.percent("amount"));
    private float wanted = 20;
    private float sharp = 20;
    private float when;

    public Focus() {
        super("focus", Icon.FOCUS, Category.SCREEN);
    }

    void tick(Minecraft client, LocalPlayer player) {
        HitResult seen = player.pick(FAR, 1, false);
        double away =
                seen.getType() == HitResult.Type.MISS ? FAR : seen.getLocation().distanceTo(player.getEyePosition());
        if (client.hitResult != null && client.hitResult.getType() == HitResult.Type.ENTITY) {
            away = client.hitResult.getLocation().distanceTo(player.getEyePosition());
        }
        wanted = (float) away;
    }

    @Override
    public void paint(Lens.Frame frame) {
        float now = Visuals.now();
        // It takes a moment, like an eye.
        float kept = (float) Math.exp(-7 * Math.clamp(now - when, 0, 0.2F));
        when = now;
        sharp = (float) Math.exp(Math.log(wanted + 0.5F) * (1 - kept) + Math.log(sharp + 0.5F) * kept) - 0.5F;
        Matrix4f values = new Matrix4f().zero().m00(sharp).m01(Math.min(1.6F, amount.part()));
        frame.run(PASS, values, 1, frame.depth(), frame.color());
    }
}
