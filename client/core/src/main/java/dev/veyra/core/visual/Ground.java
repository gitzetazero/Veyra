// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/** Another ground under the open sky: snow, rain water, black sand or lines of light. */
public final class Ground extends Live implements Lens.Painter {
    private static final Lens.Pass PASS = new Lens.Pass("ground", 3);

    private final Choice style = has(new Choice("ground", "snow", "wet", "dark", "grid", "veins"));
    private final Tint tint = has(new Tint(0));
    private final Level amount = has(new Level("amount", 100, 20, 100, 5, " %"));
    private final Roofs roofs = new Roofs();

    public Ground() {
        super("ground", Icon.GROUND, Category.WORLD);
    }

    void tick(Minecraft client, LocalPlayer player) {
        roofs.tick(client.level, player);
    }

    @Override
    public void paint(Lens.Frame frame) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (roofs.view() == null || player == null) {
            return;
        }
        Matrix4f values = new Matrix4f();
        Lens.put(values, 0, tint.at(0), style.index());
        Lens.put(values, 1, tint.at(1), amount.part());
        Vector3fc sky = Daylight.color();
        values.setColumn(2, new Vector4f(sky.x(), sky.y(), sky.z(), Visuals.now()));
        int x = frame.camera().blockPos.getX();
        int z = frame.camera().blockPos.getZ();
        values.setColumn(
                3,
                new Vector4f((float) (player.getX() - x + (x & 4095)), (float) (player.getZ() - z + (z & 4095)), 0, 0));
        frame.run(PASS, values, 1, frame.depth(), frame.color(), roofs.view());
    }
}
