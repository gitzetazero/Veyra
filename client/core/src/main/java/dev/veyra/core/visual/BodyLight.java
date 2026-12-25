// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.body.Own;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.PlayerModelType;

/** The player is made of light, night or fire. */
public final class BodyLight extends Module {
    private static final int[] UNDER = {0xFF20262E, 0xFF0C0E16, 0xFF2A2624, 0xFF4A5058, 0xFF1C2028, -1};

    private final Choice style = has(new Choice("body", "hologram", "galaxy", "fire", "crystal", "circuit", "none"));
    private final Tint tint = has(new Tint(0));
    private final Level strength = has(new Level("strength", 80, 20, 150, 10, " %"));
    private final Toggle aura = has(new Toggle("aura", true));

    public BodyLight() {
        super("body", Icon.BODY, Category.BODY);
    }

    static void start() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new Over(avatar));
            }
        });
    }

    /** How much of a body is left under its light. */
    public static int under(AvatarRenderState state) {
        BodyLight module = Modules.BODY_LIGHT;
        if (!Own.is(state) || !Own.shows(module, state)) {
            return -1;
        }
        return UNDER[module.style.index()];
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        Person.live(canvas, x, y, width, height, 0.82F, 24, this);
    }

    private static final class Over extends RenderLayer<AvatarRenderState, PlayerModel> {
        /** The nearest one to the body is the brightest. */
        private static final float[] AWAY = {0.55F, 1.15F, 1.9F};

        private final PlayerModel[] wide = shells(false);
        private final PlayerModel[] slim = shells(true);

        Over(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
            super(parent);
        }

        /** Bodies a little larger, for the air around it. */
        private static PlayerModel[] shells(boolean slim) {
            PlayerModel[] all = new PlayerModel[AWAY.length];
            for (int i = 0; i < all.length; i++) {
                all[i] = new PlayerModel(
                        LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(AWAY[i]), slim), 64, 64)
                                .bakeRoot(),
                        slim);
                // The clothes over the skin would shine twice.
                all[i].hat.skipDraw = true;
                all[i].jacket.skipDraw = true;
                for (var part :
                        new ModelPart[] {all[i].leftSleeve, all[i].rightSleeve, all[i].leftPants, all[i].rightPants}) {
                    part.skipDraw = true;
                    part.getAllParts().forEach(lower -> lower.skipDraw = true);
                }
            }
            return all;
        }

        @Override
        public void submit(
                PoseStack pose, SubmitNodeCollector to, int light, AvatarRenderState state, float yRot, float xRot) {
            Integer copy = state.getData(Copies.LIGHT);
            if (copy != null) {
                to.submitModel(
                        getParentModel(),
                        state,
                        pose,
                        Shine.of(Shine.Style.GHOST, state.skin.body().texturePath()),
                        Shine.extra(copy, 0),
                        Shine.feet(pose),
                        copy,
                        null,
                        0);
                return;
            }
            BodyLight module = Modules.BODY_LIGHT;
            if (state.isInvisible || state.isSpectator || !Own.is(state)) {
                return;
            }
            if (Own.shows(Modules.HAT, state)) {
                pose.pushPose();
                getParentModel().root().translateAndRotate(pose);
                getParentModel().translateToHead(pose);
                Modules.HAT.submit(pose, to, light);
                pose.popPose();
            }
            if (!Own.shows(module, state)) {
                return;
            }
            int color = Glow.fade(module.tint.at(0), Math.min(1, module.strength.part()));
            int feet = Shine.feet(pose);
            int extra = Shine.extra(module.tint.at(1), Visuals.now());
            var skin = state.skin.body().texturePath();
            if (module.style.index() < 5) {
                Shine.Style style = Shine.Style.values()[module.style.index()];
                to.submitModel(getParentModel(), state, pose, Shine.of(style, skin), extra, feet, color, null, 0);
            }
            if (module.aura.on()) {
                PlayerModel[] shells = state.skin.model() == PlayerModelType.SLIM ? slim : wide;
                for (int i = 0; i < shells.length; i++) {
                    int faded = Glow.fade(color, 0.62F / (1 + i));
                    to.submitModel(
                            shells[i], state, pose, Shine.of(Shine.Style.AURA, skin), extra, feet, faded, null, 0);
                }
            }
        }
    }
}
