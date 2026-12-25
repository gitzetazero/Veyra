// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.visual.Lens;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Lets VEYRA paint the ground when it is complete and before anybody stands on it. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow
    @Final
    private LevelTargetBundle targets;

    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    /** What the game goes on drawing with, if VEYRA had to stop what it was doing. */
    @Unique
    private @Nullable RenderPass veyra$next;

    @WrapOperation(
            method = "executeSolid",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeSolid(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void veyra$ground(FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, Operation<Void> original) {
        if (!Modules.GROUND.on()) {
            original.call(frame, pass);
            return;
        }
        pass.close();
        RenderTarget main = targets.main.get();
        Lens.ground(main, levelRenderState.cameraRenderState);
        RenderPass next = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(
                        () -> "Main",
                        RenderPassLayouts.COLOR_DEPTH,
                        main.getColorTextureView(),
                        main.getDepthTextureView());
        veyra$next = next;
        RenderSystem.bindDefaultUniforms(next);
        next.setUniform(
                "WaterMaskSampler",
                targets.waterMask.get().getColorTextureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        original.call(frame, next);
    }

    @WrapOperation(
            method = "lambda$addMainPass$0",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/LevelRenderer;executeSolid(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;Z)V"))
    private void veyra$goOn(
            LevelRenderer self,
            ChunkSectionsToRender chunks,
            ChunkSectionsToRender.@Nullable ImprovedFogTextures fog,
            FeatureRenderDispatcher.PreparedFrame frame,
            RenderPass pass,
            boolean water,
            Operation<Void> original,
            @Local LocalRef<RenderPass> used) {
        original.call(self, chunks, fog, frame, pass, water);
        if (veyra$next != null) {
            used.set(veyra$next);
            veyra$next = null;
        }
    }
}
