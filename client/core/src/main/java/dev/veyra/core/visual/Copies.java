// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.body.Own;
import dev.veyra.core.menu.Person;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import java.util.ArrayDeque;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

/** Bodies of light where the player was a moment ago. */
final class Copies {
    /** The colour of a body that is only light. */
    static final RenderStateDataKey<Integer> LIGHT = RenderStateDataKey.create(() -> "The light of a copy");

    private static final double APART = 0.85;
    private static final int MOST = 12;

    private record Copy(AvatarRenderState state, double x, double y, double z, float when) {}

    private final ArrayDeque<Copy> all = new ArrayDeque<>();

    void clear() {
        all.clear();
    }

    /** Leaves of a body only what the light goes over. */
    private static void empty(AvatarRenderState state) {
        Own.bare(state);
        state.isInvisible = true;
        state.isInvisibleToPlayer = true;
        state.showCape = false;
        // Their light would be twice as strong where the clothes are over the skin.
        state.showHat = false;
        state.showJacket = false;
        state.showLeftSleeve = false;
        state.showRightSleeve = false;
        state.showLeftPants = false;
        state.showRightPants = false;
        state.nameTag = null;
        state.scoreText = null;
        state.shadowPieces.clear();
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        state.headItem.clear();
        state.wornHeadType = null;
    }

    void submit(PoseStack pose, SubmitNodeCollector to, View view, CameraRenderState camera, Tint tint, float life) {
        LocalPlayer player = view.player();
        while (!all.isEmpty() && view.now() - all.peekFirst().when > life) {
            all.removeFirst();
        }
        double x = Mth.lerp(view.partial(), player.xo, player.getX());
        double y = Mth.lerp(view.partial(), player.yo, player.getY());
        double z = Mth.lerp(view.partial(), player.zo, player.getZ());
        Copy last = all.peekLast();
        EntityRenderDispatcher bodies = view.client().getEntityRenderDispatcher();
        boolean moved = last == null
                || Mth.square(x - last.x) + Mth.square(y - last.y) + Mth.square(z - last.z) > APART * APART;
        if (moved && !player.isInvisible()) {
            if (all.size() == MOST) {
                all.removeFirst();
            }
            if (bodies.getRenderer(player).createRenderState(player, view.partial())
                    instanceof AvatarRenderState state) {
                empty(state);
                all.addLast(new Copy(state, x, y, z, view.now()));
            }
        }
        for (Copy copy : all) {
            double dx = copy.x - x;
            double dy = copy.y - y;
            double dz = copy.z - z;
            // The one where the player still is would only make them brighter.
            float away = Math.clamp((float) (dx * dx + dy * dy + dz * dz) * 4 - 0.2F, 0, 1);
            float left = 1 - (view.now() - copy.when) / life;
            if (away <= 0) {
                continue;
            }
            copy.state.setData(LIGHT, Glow.fade(tint.at(1 - 0.3F * left), 0.85F * left * away));
            bodies.submit(copy.state, camera, view.x(copy.x), view.y(copy.y), view.z(copy.z), pose, to);
        }
    }

    static void show(Canvas canvas, int x, int y, int width, int height, float left, Tint tint) {
        Person.live(canvas, x, y, width, height, 0.82F, 100, null, state -> {
            if (state instanceof AvatarRenderState body) {
                empty(body);
                body.setData(LIGHT, Glow.fade(tint.at(1 - left), 0.55F * left));
            }
        });
    }
}
