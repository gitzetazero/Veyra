// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.veyra.core.modules.Modules;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Puts the light of all the visual modules in the world, with a single call to the graphics card. */
public final class Visuals {
    /** Taken the first time it is needed: the game changes its clock while it starts. */
    private static long start;

    private static final Glow GLOW = new Glow();

    /** The ones that are on. */
    private static List<Visual> shown = List.of();

    private static @Nullable LocalPlayer who;
    private static float last;

    private Visuals() {}

    /** Seconds since the game started. */
    public static float now() {
        long nanos = Util.getNanos();
        if (start == 0) {
            start = nanos;
        }
        return (nanos - start) / 1e9F;
    }

    public static void start() {
        BodyLight.start();
        LevelRenderEvents.COLLECT_SUBMITS.register(Visuals::draw);
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> {
            if (!Modules.OUTLINE.on() || state.highContrast()) {
                return true;
            }
            Modules.OUTLINE.aim(state);
            return false;
        });
        LevelRenderEvents.END_EXTRACTION.register(context -> {
            Modules.HURT.paint();
            if (Modules.SKY.on() && !Modules.SKY.clouds()) {
                context.levelState().cloudColor = 0;
            }
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player) {
                if (Modules.DING.on()) {
                    Modules.DING.hit();
                }
                if (Modules.HITS.on()) {
                    Modules.HITS.hit(entity);
                }
                if (Modules.TARGET.on() && entity instanceof LivingEntity living) {
                    Modules.TARGET.hit(living);
                }
                if (Modules.KILLS.on() && entity instanceof LivingEntity living) {
                    Modules.KILLS.hit(living);
                }
            }
            return InteractionResult.PASS;
        });
    }

    /** The modules that are on have changed. */
    public static void list() {
        List<Visual> next = Modules.ALL.stream()
                .filter(module -> module instanceof Visual && module.on())
                .map(Visual.class::cast)
                .toList();
        for (Visual visual : shown) {
            if (!next.contains(visual)) {
                visual.forget();
            }
        }
        shown = next;
        Lens.list();
    }

    public static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player != who) {
            who = player;
            shown.forEach(Visual::forget);
        }
        if (player != null && !client.isPaused()) {
            for (Visual visual : shown) {
                visual.tick(client, player);
            }
            Modules.EMOTES.tick(client, player);
            if (Modules.GROUND.on()) {
                Modules.GROUND.tick(client, player);
            }
            if (Modules.FOCUS.on()) {
                Modules.FOCUS.tick(client, player);
            }
        }
    }

    private static void draw(LevelSubmitContext context) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (shown.isEmpty() || player == null) {
            return;
        }
        CameraRenderState camera = context.levelState().cameraRenderState;
        float now = now();
        float step = client.isPaused() ? 0 : Math.clamp(now - last, 0, 0.1F);
        last = now;
        View view = new View(
                client,
                player,
                camera.pos.x,
                camera.pos.y,
                camera.pos.z,
                camera.orientation.transform(new Vector3f(1, 0, 0)),
                camera.orientation.transform(new Vector3f(0, 1, 0)),
                camera.isFirstPerson,
                client.getDeltaTracker().getGameTimeDeltaPartialTick(false),
                now,
                step);
        for (Visual visual : shown) {
            if (visual instanceof Stage stage) {
                stage.submit(context.poseStack(), context.submitNodeCollector(), camera, view);
            }
        }
        context.submitNodeCollector()
                .submitCustomGeometry(context.poseStack(), Glow.WORLD, (pose, buffer) -> all(view, buffer));
    }

    private static void all(View view, VertexConsumer buffer) {
        GLOW.to(buffer);
        for (Visual visual : shown) {
            visual.draw(GLOW, view);
        }
    }
}
