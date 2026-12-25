// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/** Light that comes between leaves and houses. */
public final class Rays extends Live implements Lens.Painter {
    private static final Lens.Pass PASS = new Lens.Pass("rays", 2);

    private final Tint tint = has(new Tint(5));
    private final Level amount = has(Level.percent("amount"));

    public Rays() {
        super("rays", Icon.RAYS, Category.WORLD);
    }

    @Override
    public void paint(Lens.Frame frame) {
        Minecraft client = Minecraft.getInstance();
        CameraRenderState camera = frame.camera();
        if (client.level == null || !client.level.dimensionType().hasSkyLight() || camera.fogType != FogType.NONE) {
            return;
        }
        Vector3fc sun = Daylight.sun();
        Vector4f at = new Matrix4f(camera.projectionMatrix)
                .mul(camera.viewRotationMatrix)
                .transform(new Vector4f(sun.x(), sun.y(), sun.z(), 0));
        if (at.w <= 0.05F) {
            return;
        }
        float x = at.x / at.w * 0.5F + 0.5F;
        float y = at.y / at.w * 0.5F + 0.5F;
        // It goes out little by little as the sun leaves the screen, or goes under the ground.
        float off = Math.max(Math.abs(x - 0.5F), Math.abs(y - 0.5F));
        float seen = Math.clamp((1.1F - off) * 2, 0, 1) * Math.clamp((sun.y() + 0.04F) * 8, 0, 1);
        if (seen <= 0) {
            return;
        }
        Matrix4f values = new Matrix4f().setColumn(0, new Vector4f(x, y, seen, amount.part()));
        Vector3fc sky = Daylight.color();
        float bright = 0.35F + 0.65F * Math.max(sky.x(), Math.max(sky.y(), sky.z()));
        int color = tint.at(0.25F);
        values.setColumn(
                1, new Vector4f(Lens.red(color) * bright, Lens.green(color) * bright, Lens.blue(color) * bright, 0));
        frame.run(PASS, values, 1, frame.depth(), frame.color());
    }
}
