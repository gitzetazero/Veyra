// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    private boolean isPanoramicMode;

    @Shadow
    private float xRot;

    @Shadow
    private float yRot;

    @Shadow
    private Vec3 position;

    @Shadow
    private @Nullable Level level;

    @Shadow
    private @Nullable Entity entity;

    @Shadow
    @Final
    private Vector3f left;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float veyra$zoom(float angle) {
        if (isPanoramicMode) {
            return angle;
        }
        int chosen = Minecraft.getInstance().options.fov().get();
        return Modules.SIGHT.angle(angle, chosen) * Modules.ZOOM.view();
    }

    @ModifyArg(
            method = "update",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setupPerspective(FFFFF)V"),
            index = 3)
    private float veyra$stretch(float width) {
        return Modules.SIGHT.width(width);
    }

    /** Behind the player, before the game looks for how far it can go. */
    @Inject(
            method = "alignWithEntity",
            at =
                    @At(
                            value = "FIELD",
                            target = "Lnet/minecraft/client/Camera;detached:Z",
                            opcode = Opcodes.PUTFIELD,
                            shift = At.Shift.AFTER))
    private void veyra$follow(CallbackInfo info) {
        if (!Modules.FOLLOW.on()
                || Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            return;
        }
        float kept = Modules.FOLLOW.kept();
        setPosition(Modules.FOLLOW.place(position, kept));
        setRotation(Modules.FOLLOW.turn(yRot, kept), Modules.FOLLOW.lean(xRot, kept));
        float side = Modules.FOLLOW.side();
        if (side == 0 || level == null || entity == null) {
            return;
        }
        // Not into a wall.
        Vec3 way = new Vec3(left).scale(-side);
        Vec3 margin = way.normalize().scale(0.3);
        HitResult hit = level.clip(new ClipContext(
                position, position.add(way).add(margin), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
        setPosition(
                hit.getType() == HitResult.Type.MISS
                        ? position.add(way)
                        : hit.getLocation().subtract(margin));
    }

    @ModifyArg(
            method = "alignWithEntity",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float veyra$away(float usual) {
        return Modules.FOLLOW.away(usual);
    }
}
