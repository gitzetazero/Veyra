// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/** All the light on the player's hands, in two passes whatever is on. */
final class HandLens {
    private static final Lens.Pass PAST = new Lens.Pass("hand_past", 2);
    private static final Lens.Pass SHOW = new Lens.Pass("hand", 2, BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
    private static final float LEAST_STEP = 1 / 90F;

    private final @Nullable TextureTarget[] past = new TextureTarget[2];
    private final Matrix4f held = new Matrix4f();
    private final Vector4f before = new Vector4f();
    private boolean holds;
    private boolean swung;
    private int current;
    private float when = -1;

    /** Where the main hand holds something in this picture. */
    void hold(Matrix4fc pose, int way) {
        // As the game holds tools and weapons.
        held.set(pose)
                .translate(way * 0.0706F, 0.2F, 0.0706F)
                .rotateXYZ(0, way * -Mth.HALF_PI, way * 25 * Mth.DEG_TO_RAD)
                .scale(0.68F);
        holds = true;
    }

    /** From the hand to the end of what it holds, on the screen. */
    private Vector4f blade(CameraRenderState camera, float wide) {
        Vector4f from = seen(camera, wide, -0.22F);
        Vector4f to = seen(camera, wide, 0.5F);
        return new Vector4f(from.x, from.y, to.x, to.y);
    }

    private Vector4f seen(CameraRenderState camera, float wide, float along) {
        Vector4f place = camera.viewRotationMatrix.transform(held.transform(new Vector4f(along, along, 0, 1)));
        float far = Math.max(0.05F, -place.z) * 2 * (float) Math.tan(camera.hudFov * Mth.DEG_TO_RAD / 2);
        return place.set(0.5F + place.x / (far * wide), 0.5F + place.y / far, 0, 0);
    }

    void paint(RenderTarget main, GpuTextureView depth, CameraRenderState camera) {
        HandLight light = Modules.HAND_LIGHT;
        HandFire fire = Modules.HAND_FIRE;
        HandEcho echo = Modules.HAND_ECHO;
        Blade blade = Modules.BLADE;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(light.on() || fire.on() || echo.on() || blade.on())) {
            return;
        }
        float now = Visuals.now();
        float step = now - when;
        boolean fresh = step > 0.5F;
        if (step >= LEAST_STEP) {
            when = now;
            int next = 1 - current;
            for (int i = 0; i < 2; i++) {
                TextureTarget old = past[i];
                past[i] = Lens.like(past[i], "VEYRA hands " + i, main.width / 2, main.height / 2);
                if (old == null || fresh) {
                    RenderSystem.getDevice()
                            .createCommandEncoder()
                            .clearColorTexture(past[i].getColorTexture(), new Vector4f());
                }
            }
            step = Math.min(step, 0.1F);
            Vector4f there = holds ? blade(camera, (float) main.width / main.height) : before;
            boolean swings = holds && blade.swings(player);
            Vector4f here = swings && swung && !fresh ? before : there;
            Matrix4f values = new Matrix4f()
                    .setColumn(
                            0,
                            new Vector4f(
                                    left(echo.on() ? echo.length() : 0, step),
                                    left(fire.on() ? fire.length() : 0, step),
                                    left(blade.on() ? blade.length() : 0, step),
                                    swings ? 1 : 0))
                    .setColumn(1, new Vector4f(now % 1000, step, 0, 0))
                    .setColumn(2, here)
                    .setColumn(3, there);
            before.set(there);
            swung = swings;
            holds = false;
            PAST.run(
                    past[next].getColorTextureView(),
                    new Matrix4f(),
                    values,
                    1,
                    depth,
                    past[current].getColorTextureView());
            current = next;
        }
        if (past[current] == null) {
            return;
        }
        Matrix4f values = new Matrix4f()
                .setColumn(0, light.values(light.style()))
                .setColumn(1, fire.values(now % 1000))
                .setColumn(2, echo.values(0))
                .setColumn(3, blade.values(0));
        SHOW.run(main.getColorTextureView(), new Matrix4f(), values, 1, depth, past[current].getColorTextureView());
    }

    /** How much stays after a moment of something that lasts these seconds. */
    private static float left(float seconds, float step) {
        return seconds <= 0 ? 0 : (float) Math.pow(0.03, step / seconds);
    }
}
