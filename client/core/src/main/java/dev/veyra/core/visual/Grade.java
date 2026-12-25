// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** The colours of the whole picture. */
public final class Grade extends Live {
    private static final Lens.Pass PASS = new Lens.Pass("grade", 1);

    private final Choice style = has(new Choice("grade", "vivid", "warm", "cold", "cinema", "noir", "film", "dream"));
    private final Level strength = has(new Level("strength", 100, 0, 100, 5, " %"));
    private final Level glow = has(new Level("glow", 50, 0, 200, 10, " %"));
    private final Level edges = has(new Level("edges", 30, 0, 100, 5, " %"));

    public Grade() {
        super("grade", Icon.GRADE, Category.SCREEN);
    }

    void paint(RenderTarget main, GpuTextureView picture) {
        Matrix4f values = new Matrix4f()
                .setColumn(0, new Vector4f(style.index(), strength.part(), edges.part(), Visuals.now()))
                .setColumn(1, new Vector4f(glow.part(), 0, 0, 0));
        PASS.run(main.getColorTextureView(), new Matrix4f(), values, 1, picture);
    }
}
