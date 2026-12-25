// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Icon;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/** Water with waves that shows the sky and what is around it. */
public final class Water extends Live implements Lens.Painter {
    private static final Lens.Pass PASS = new Lens.Pass("water", 2);

    private final Tint tint = has(new Tint(1));
    private final Level waves = has(Level.percent("waves"));
    private final Level mirror = has(Level.percent("mirror"));

    public Water() {
        super("water", Icon.WATER, Category.WORLD);
    }

    @Override
    public void paint(Lens.Frame frame) {
        if (frame.camera().fogType != FogType.NONE) {
            return;
        }
        Matrix4f values = new Matrix4f();
        Lens.put(values, 0, tint.at(0), Visuals.now());
        Lens.put(values, 1, tint.at(1), waves.part());
        Vector3fc sky = Daylight.color();
        values.setColumn(2, new Vector4f(sky.x(), sky.y(), sky.z(), mirror.part()));
        Vector3fc sun = Daylight.sun();
        values.setColumn(3, new Vector4f(sun.x(), sun.y(), sun.z(), 0));
        frame.run(PASS, values, 1, frame.depth(), frame.color());
    }
}
