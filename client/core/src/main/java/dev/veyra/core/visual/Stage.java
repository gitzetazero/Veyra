// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.LightLayer;

/** A visual with whole figures in the world, and not only light. */
interface Stage {
    void submit(PoseStack pose, SubmitNodeCollector to, CameraRenderState camera, View view);

    /** The light that there is at a place of the world. */
    static int light(View view, double x, double y, double z) {
        BlockPos at = BlockPos.containing(x, y, z);
        var level = view.player().level();
        return LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, at), level.getBrightness(LightLayer.SKY, at));
    }
}
