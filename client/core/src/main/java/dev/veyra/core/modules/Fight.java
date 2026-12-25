// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What has happened in the fight that the player is in. It only looks: nothing here changes a hit. */
final class Fight {
    /** After this without a hit that lands, in milliseconds, the row of them is over. */
    private static final long ROW = 3000;

    /** The server says that somebody was hurt a little after the hit. */
    private static final long ANSWER = 700;

    private static @Nullable LivingEntity who;
    private static float reach;
    private static long hit;
    private static long landed;
    private static int row;
    private static int hurtBefore;
    private static int hurtOwn;

    private Fight() {}

    static void start() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, result) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player) {
                hit = Util.getMillis();
                reach = far(player.getEyePosition(), player.getViewVector(1), entity);
                LivingEntity next = entity instanceof LivingEntity living ? living : null;
                if (next != who) {
                    who = next;
                    hurtBefore = next == null ? 0 : next.hurtTime;
                }
            }
            return InteractionResult.PASS;
        });
    }

    /** From the eyes to where the look meets the body, or to its nearest part if the look has already left it. */
    private static float far(Vec3 eyes, Vec3 look, Entity entity) {
        AABB body = entity.getBoundingBox();
        if (body.contains(eyes)) {
            return 0;
        }
        return (float) body.clip(eyes, eyes.add(look.scale(8)))
                .orElseGet(() -> new Vec3(
                        Math.clamp(eyes.x, body.minX, body.maxX),
                        Math.clamp(eyes.y, body.minY, body.maxY),
                        Math.clamp(eyes.z, body.minZ, body.maxZ)))
                .distanceTo(eyes);
    }

    static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null) {
            who = null;
            row = 0;
            hit = 0;
            return;
        }
        long now = Util.getMillis();
        if (who != null) {
            if (who.hurtTime > hurtBefore && now - hit < ANSWER) {
                row++;
                landed = now;
            }
            hurtBefore = who.hurtTime;
            if (who.isRemoved()) {
                who = null;
            }
        }
        if (player.hurtTime > hurtOwn || now - landed > ROW) {
            row = 0;
        }
        hurtOwn = player.hurtTime;
    }

    /** The last one that the player hit, for some seconds. */
    static @Nullable LivingEntity rival(long seconds) {
        return Util.getMillis() - hit < seconds * 1000 ? who : null;
    }

    static boolean fresh(long seconds) {
        return hit != 0 && Util.getMillis() - hit < seconds * 1000;
    }

    static float reach() {
        return reach;
    }

    static int row() {
        return row;
    }
}
