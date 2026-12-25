// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.body.Joints;
import dev.veyra.core.body.Own;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin implements Joints.Bends {
    @Unique
    private final @Nullable ModelPart[] veyra$joints = new ModelPart[4];

    @Unique
    private final @Nullable ModelPart[] veyra$sleeves = new ModelPart[4];

    @Inject(
            method = "<init>(Lnet/minecraft/client/model/geom/ModelPart;Ljava/util/function/Function;)V",
            at = @At("TAIL"))
    private void veyra$find(ModelPart root, Function<?, ?> type, CallbackInfo info) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        Joints.find(
                new ModelPart[] {model.rightArm, model.leftArm, model.rightLeg, model.leftLeg},
                veyra$joints,
                veyra$sleeves);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void veyra$move(HumanoidRenderState state, CallbackInfo info) {
        Own.move((HumanoidModel<?>) (Object) this, state);
    }

    @Override
    public @Nullable ModelPart veyra$joint(int which) {
        return veyra$joints[which];
    }

    @Override
    public @Nullable ModelPart veyra$sleeve(int which) {
        return veyra$sleeves[which];
    }
}
