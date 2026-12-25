// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.veyra.core.VeyraClient;
import java.util.Locale;
import java.util.function.BiFunction;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Light over a whole body, following its shape. What it needs to know goes where the game puts light and wounds. */
public final class Shine {
    /** The ways of shining that the shader knows, in its order. */
    public enum Style {
        HOLOGRAM,
        GALAXY,
        FIRE,
        CRYSTAL,
        CIRCUIT,
        AURA,
        GHOST
    }

    private record Key(Style style, @Nullable OitStage oit) {}

    private static final BiFunction<Style, Identifier, RenderType> TYPES =
            Util.memoize((style, texture) -> RenderType.create(
                    "veyra_shine_" + style.name().toLowerCase(Locale.ROOT),
                    RenderSetup.builder(stage -> RenderPipelines.dynamicPipeline(
                                    new Key(style, stage), "veyra_shine", Shine::pipeline))
                            .withTexture("Sampler0", texture)
                            .createRenderSetup()));

    private Shine() {}

    static RenderType of(Style style, Identifier texture) {
        return TYPES.apply(style, texture);
    }

    private static RenderPipeline pipeline(Key key) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                .withVertexShader(VeyraClient.id("core/shine"))
                .withFragmentShader(VeyraClient.id("core/shine"))
                .withShaderDefine("STYLE", key.style.ordinal())
                .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                .withVertexBinding(0, DefaultVertexFormat.ENTITY)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withCull(key.style != Style.AURA)
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false));
        return RenderPipelines.finishDynamicPipeline(
                builder,
                "veyra_shine",
                true,
                key.oit,
                plain -> plain.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING)),
                together -> together.withShaderDefine("OIT_ADDITIVE"),
                null,
                null);
    }

    /** Where the feet of a body are and how large its blocks are, as two small numbers. */
    static int feet(PoseStack pose) {
        Matrix4f now = pose.last().pose();
        Vector3f foot = now.transformPosition(new Vector3f(0, 1.5F, 0));
        Vector3f above = now.transformPosition(new Vector3f(0, 0.5F, 0));
        int low = Float.floatToFloat16(foot.y) & 0xFFFF;
        int tall = Float.floatToFloat16(above.y - foot.y) & 0xFFFF;
        return tall << 16 | low;
    }

    /** The second colour and the moment, in a lap of 16 seconds. */
    static int extra(int color, float now) {
        int red = color >> 19 & 31;
        int green = color >> 10 & 63;
        int blue = color >> 3 & 31;
        int moment = (int) (now / 16 % 1 * 4096) & 4095;
        return moment << 16 | red << 11 | green << 5 | blue;
    }
}
