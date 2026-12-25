// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A small creature that goes with the player and has something to say. Only they see it. */
public final class Pet extends Visual implements Stage {
    private static final float SIZE = 0.62F;
    private static final double LOST = 14;
    private static final int PHRASES = 8;
    private static final float TALK = 4.5F;

    private final Choice kind = has(new Choice("pet", "cat", "dragon", "ghost", "robot", "penguin", "cloud"));
    private final Tint tint = has(new Tint(0));
    private final Level size = has(Level.percent("size"));
    private final Toggle talks = has(new Toggle("talks", true));
    private @Nullable Figure figure;
    private int made = -1;
    private double x;
    private double y;
    private double z;
    private float turn;
    private float step;
    private float fast;
    private boolean here;
    private @Nullable Component words;
    private float spoke;
    private float next = -1;
    private boolean hurt;

    public Pet() {
        super("pet", Icon.PET, Category.BODY);
    }

    private Pets which() {
        return Pets.values()[kind.index()];
    }

    private Figure figure() {
        int wanted = 31 * Pets.key(tint) + kind.index();
        if (figure == null || made != wanted) {
            made = wanted;
            figure = which().make(tint.at(0), tint.at(1));
        }
        return figure;
    }

    @Override
    public void preview(Canvas canvas, int left, int top, int width, int height) {
        float now = Visuals.now();
        Pets pet = which();
        float block = height * 1.05F * Math.min(1.1F, size.part());
        figure().show(
                        canvas,
                        left + width / 2F,
                        top + height * (pet.flies ? 0.84F : 0.86F),
                        block,
                        28,
                        pose -> pet.move(pose, now, now * 0.9F, pet.flies ? 0.1F : 0.7F));
    }

    @Override
    void forget() {
        here = false;
        words = null;
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        float now = Visuals.now();
        if (!talks.on()) {
            words = null;
            return;
        }
        if (next < 0) {
            next = now + 6;
        }
        boolean low = player.getHealth() < 7 && player.getHealth() > 0;
        if (low && !hurt) {
            say("low", now);
        } else if (now > next) {
            say(Integer.toString(ThreadLocalRandom.current().nextInt(PHRASES)), now);
        }
        hurt = low;
        if (words != null && now - spoke > TALK) {
            words = null;
        }
    }

    private void say(String what, float now) {
        words = Component.translatable("veyra.pet." + what);
        spoke = now;
        next = now + ThreadLocalRandom.current().nextInt(35, 80);
    }

    @Override
    void draw(Glow glow, View view) {
        if (here && which().flies) {
            // A little light under the ones that fly.
            glow.ground(
                    Glow.Shape.DISC,
                    view.x(x),
                    view.y(y) - 0.12F,
                    view.z(z),
                    0.30F * size.part(),
                    0,
                    Glow.fade(tint.at(0.5F), 0.35F));
        }
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector to, CameraRenderState camera, View view) {
        LocalPlayer player = view.player();
        Pets pet = which();
        double px = Mth.lerp(view.partial(), player.xo, player.getX());
        double py = Mth.lerp(view.partial(), player.yo, player.getY());
        double pz = Mth.lerp(view.partial(), player.zo, player.getZ());
        float body = Mth.rotLerp(view.partial(), player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        double wantX;
        double wantZ;
        double wantY;
        double keep = pet.flies ? 0 : 1.5;
        if (pet.flies) {
            wantX = px - Mth.cos(body) * 0.95 + Mth.sin(body) * 0.25;
            wantZ = pz - Mth.sin(body) * 0.95 - Mth.cos(body) * 0.25;
            wantY = py + 1.35 + 0.09 * Mth.sin(view.now() * 1.9F);
        } else {
            wantX = px;
            wantZ = pz;
            wantY = py;
        }
        double far = Math.sqrt((wantX - x) * (wantX - x) + (wantY - y) * (wantY - y) + (wantZ - z) * (wantZ - z));
        if (!here || far > LOST) {
            x = wantX - (pet.flies ? 0 : Mth.cos(body) * 1.2);
            z = wantZ - (pet.flies ? 0 : Mth.sin(body) * 1.2);
            y = wantY;
            here = true;
        }
        double dx = wantX - x;
        double dz = wantZ - z;
        double away = Math.sqrt(dx * dx + dz * dz);
        double go = Math.max(0, away - keep);
        float follow = 1 - (float) Math.exp(-(pet.flies ? 5.5F : 3.6F) * view.step());
        double moved = go * follow;
        if (away > 0.001) {
            x += dx / away * moved;
            z += dz / away * moved;
        }
        double floor = pet.flies ? wantY : ground(view, wantY);
        y += (floor - y) * (1 - Math.exp(-10 * view.step()));
        float speed = view.step() > 0 ? (float) (moved / view.step()) : 0;
        fast += (Math.min(1, speed / 3) - fast) * Math.min(1, view.step() * 8);
        step += (float) moved;
        float face = speed > 0.35F
                ? (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90
                : pet.flies ? body * Mth.RAD_TO_DEG : (float) (Mth.atan2(pz - z, px - x) * Mth.RAD_TO_DEG) - 90;
        turn += Mth.wrapDegrees(face - turn) * Math.min(1, view.step() * 7);
        if (view.own() && (x - view.x()) * (x - view.x()) + (z - view.z()) * (z - view.z()) < 0.3) {
            return;
        }
        float now = view.now();
        float walked = step;
        float quick = fast;
        int light = Stage.light(view, x, y + 0.4, z);
        float big = SIZE * size.part();
        figure().submit(
                        pose,
                        to,
                        view.x(x),
                        view.y(y),
                        view.z(z),
                        turn,
                        big,
                        light,
                        parts -> pet.move(parts, now, walked, quick));
        // Next to the camera its words would cover the game.
        double near = view.x(x) * view.x(x) + view.y(y) * view.y(y) + view.z(z) * view.z(z);
        if (words != null && near > 5) {
            pose.pushPose();
            pose.translate(view.x(x), view.y(y), view.z(z));
            to.submitNameTag(pose, new Vec3(0, 0.62 * big / SIZE, 0), 0, words, false, light, camera);
            pose.popPose();
        }
    }

    /** The top of what is under it, not far from the player's height. */
    private double ground(View view, double from) {
        var level = view.player().level();
        for (int i = 1; i >= -4; i--) {
            BlockPos at = BlockPos.containing(x, from + i, z);
            VoxelShape shape = level.getBlockState(at).getCollisionShape(level, at);
            if (!shape.isEmpty()) {
                double top = at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                if (top <= from + 1.3) {
                    return top;
                }
            }
        }
        return from;
    }
}
