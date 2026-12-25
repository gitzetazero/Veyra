// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.body.Joints;
import dev.veyra.core.body.Own;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @ModifyReturnValue(method = "createMesh", at = @At("RETURN"))
    private static MeshDefinition veyra$cut(MeshDefinition mesh, CubeDeformation scale, boolean slim) {
        Joints.cut(mesh, scale, slim);
        return mesh;
    }

    @ModifyReturnValue(method = "createArmorMeshSet", at = @At("RETURN"))
    private static ArmorModelSet<MeshDefinition> veyra$cutArmor(
            ArmorModelSet<MeshDefinition> armor, CubeDeformation inner, CubeDeformation outer) {
        return Joints.cut(armor, inner, outer);
    }

    /** The lower halves of the sleeves are seen when the upper ones are. */
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void veyra$sleeves(AvatarRenderState state, CallbackInfo info) {
        PlayerModel model = (PlayerModel) (Object) this;
        Joints.Bends bends = (Joints.Bends) model;
        ModelPart[] uppers = {model.rightSleeve, model.leftSleeve, model.rightPants, model.leftPants};
        for (int i = 0; i < uppers.length; i++) {
            ModelPart lower = bends.veyra$sleeve(i);
            if (lower != null) {
                lower.visible = uppers[i].visible;
            }
        }
        model.head.visible = !Own.headless(state);
    }

    /** What the hand holds goes where the elbow takes it. */
    @Inject(
            method =
                    "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("TAIL"))
    private void veyra$hold(AvatarRenderState state, HumanoidArm arm, PoseStack pose, CallbackInfo info) {
        ModelPart joint =
                ((Joints.Bends) this).veyra$joint(arm == HumanoidArm.RIGHT ? Joints.RIGHT_ARM : Joints.LEFT_ARM);
        if (joint != null && (joint.xRot != 0 || joint.zRot != 0)) {
            joint.translateAndRotate(pose);
            pose.translate(-joint.x / 16, -joint.y / 16, -joint.z / 16);
        }
    }
}
