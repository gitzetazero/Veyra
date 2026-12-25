// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The light that comes from the sky now and where from, for what VEYRA paints on the world. */
public final class Daylight {
    private static final Vector3f COLOR = new Vector3f(1);
    private static final Vector3f SUN = new Vector3f(0, 1, 0);

    private Daylight() {}

    /** The same sums as the game does for what is under the open sky. */
    public static void take(LightmapRenderState state) {
        COLOR.set(
                lit(state, state.skyLightColor, 0),
                lit(state, state.skyLightColor, 1),
                lit(state, state.skyLightColor, 2));
    }

    private static float lit(LightmapRenderState state, Vector3fc sky, int part) {
        float value = Math.clamp(sky.get(part) * state.skyFactor + 0.6F * state.ambientColor.get(part), 0, 1);
        value = Mth.lerp(state.nightVisionEffectIntensity, value, 1);
        float left = 1 - value;
        return Mth.lerp(Math.min(1, state.brightness), value, 1 - left * left * left * left);
    }

    public static void take(SkyRenderState state) {
        float angle = Mth.sin(state.sunAngle + Mth.HALF_PI) >= 0 ? state.sunAngle : state.moonAngle;
        SUN.set(0, 1, 0).rotateX(angle).rotateY(-Mth.HALF_PI);
    }

    static Vector3fc color() {
        return COLOR;
    }

    /** Towards the sun, or the moon if it is night. */
    static Vector3fc sun() {
        return SUN;
    }
}
