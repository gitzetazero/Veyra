// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The world smears as the player looks around, like in a film. */
public final class Blur extends Live implements Lens.Painter {
    private static final Lens.Pass PASS = new Lens.Pass("motion", 2);
    /** How long a camera of cinema leaves the light come in. */
    private static final float OPEN = 1 / 60F;

    private static final float FASTEST = 40;
    private static final double JUMP = 8;

    private final Level amount = has(Level.percent("amount"));
    private final Matrix4f before = new Matrix4f();
    private Vec3 where = Vec3.ZERO;
    private float when = -1;

    public Blur() {
        super("blur", Icon.BLUR, Category.SCREEN);
    }

    @Override
    public void paint(Lens.Frame frame) {
        CameraRenderState camera = frame.camera();
        Matrix4f now = new Matrix4f(camera.projectionMatrix).mul(camera.viewRotationMatrix);
        float moment = Visuals.now();
        float passed = moment - when;
        Vec3 gone = camera.pos.subtract(where);
        if (passed > 0 && passed < 0.25F && gone.length() < JUMP) {
            Matrix4f back = new Matrix4f(before)
                    .translate((float) gone.x, (float) gone.y, (float) gone.z)
                    .mul(new Matrix4f(now).invert());
            frame.run(PASS, back, amount.part() * Math.min(FASTEST, OPEN / passed), frame.depth(), frame.color());
        }
        if (passed != 0) {
            before.set(now);
            where = camera.pos;
            when = moment;
        }
    }
}
