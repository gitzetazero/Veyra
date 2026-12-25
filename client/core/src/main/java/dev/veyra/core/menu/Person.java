// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import com.mojang.authlib.GameProfile;
import dev.veyra.core.link.Worn;
import dev.veyra.core.modules.Module;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Scene;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.ClientAsset;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The player, standing at one side of the first screen and following the mouse. */
public final class Person {
    /** Height of the game's model, in blocks. */
    private static final float MODEL = 2.125F;

    /** Height of the player, in blocks. */
    private static final float TALL = 1.9F;

    /** The buttons in the middle and some air at both sides. */
    private static final int BUTTONS = 100 + 16;

    /** The feet are in the dark, as everything near the edge of the screen. */
    private static final int SHADE = 0xE0060A0E;

    private final Model.Simple wide;
    private final Model.Simple slim;
    private final Model.Simple cape;
    private final Supplier<PlayerSkin> skin;
    private final Component name;
    private final UUID id;

    public Person(Minecraft minecraft) {
        GameProfile profile = minecraft.getGameProfile();
        id = minecraft.getUser().getProfileId();
        wide = new Model.Simple(
                minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
        slim = new Model.Simple(
                minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
        cape = new Model.Simple(
                minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER_CAPE), RenderTypes::entityTranslucent);
        skin = minecraft.getSkinManager().createLookup(profile, false);
        name = Skin.title(Component.literal(minecraft.getUser().getName()));
    }

    private static @Nullable Person shared;

    private static Person shared() {
        Minecraft minecraft = Minecraft.getInstance();
        if (shared == null || !shared.id.equals(minecraft.getUser().getProfileId())) {
            shared = new Person(minecraft);
        }
        return shared;
    }

    /** The player standing in a picture, `tall` pixels high and with the feet at `ground`. */
    public static void stand(Canvas canvas, int middle, float ground, float tall, float turned) {
        body(canvas, middle, ground, tall, turned, shared().skin());
    }

    /** The same with another skin, and with its cape. */
    public static void show(Canvas canvas, int middle, float ground, float tall, float turned, PlayerSkin skin) {
        ClientAsset.Texture cape = skin.cape();
        boolean behind = Mth.cos(turned * Mth.DEG_TO_RAD) > 0;
        if (cape != null && behind) {
            cape(canvas, middle, ground, tall, turned, cape);
        }
        body(canvas, middle, ground, tall, turned, skin);
        if (cape != null && !behind) {
            cape(canvas, middle, ground, tall, turned, cape);
        }
    }

    private static void cape(
            Canvas canvas, int middle, float ground, float tall, float turned, ClientAsset.Texture cape) {
        Model.Simple model = shared().cape;
        model.root().resetPose();
        ModelPart cloth = model.root().getChild("body").getChild("cape");
        cloth.resetPose();
        cloth.xRot += 0.12F;
        picture(canvas, model, cape.texturePath(), middle, ground, tall, turned);
    }

    private static void body(Canvas canvas, int middle, float ground, float tall, float turned, PlayerSkin now) {
        Model.Simple model = now.model() == PlayerModelType.SLIM ? shared().slim : shared().wide;
        picture(canvas, model, now.body().texturePath(), middle, ground, tall, turned);
    }

    private static void picture(
            Canvas canvas, Model.Simple model, Identifier texture, int middle, float ground, float tall, float turned) {
        // This is drawn in a picture of its own, which goes by the game's units.
        float scale = Minecraft.getInstance().getWindow().getGuiScale();
        int half = Math.round(tall * 0.3F / scale);
        int x = Math.round(middle / scale);
        canvas.graphics()
                .skin(
                        model,
                        texture,
                        0.97F * tall / scale / MODEL,
                        -4,
                        turned,
                        -MODEL / 2,
                        x - half,
                        Math.round((ground - tall) / scale),
                        x + half,
                        Math.round(ground / scale));
    }

    private static final RenderStateDataKey<Module> SHOWS = RenderStateDataKey.create(() -> "The module of a picture");

    /** What the body that is being made will show. */
    private static @Nullable Module making;

    /** The module that a body is there to show, which it does even while it is off. */
    public static @Nullable Module shows(EntityRenderState state) {
        return making != null ? making : state.getData(SHOWS);
    }

    /**
     * The player as they are in the world, with everything they wear, to show what a module does.
     *
     * @param part how much of the height it takes
     */
    public static void live(
            Canvas canvas, int x, int y, int width, int height, float part, float turned, @Nullable Module module) {
        live(canvas, x, y, width, height, part, turned, module, state -> {});
    }

    /** @param change what else is different about this body */
    public static void live(
            Canvas canvas,
            int x,
            int y,
            int width,
            int height,
            float part,
            float turned,
            @Nullable Module module,
            Consumer<EntityRenderState> change) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            stand(canvas, x + width / 2, y + height * (0.5F + part / 2), height * part, turned);
            return;
        }
        making = module;
        EntityRenderState state =
                minecraft.getEntityRenderDispatcher().getRenderer(player).createRenderState(player, 1);
        making = null;
        state.setData(SHOWS, module);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        state.scoreText = null;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180 + turned;
            living.yRot = 0;
            living.xRot = 0;
            living.hasRedOverlay = false;
        }
        change.accept(state);
        float scale = minecraft.getWindow().getGuiScale();
        canvas.graphics()
                .entity(
                        state,
                        height * part / TALL / scale,
                        new Vector3f(0, TALL / 2, 0),
                        new Quaternionf().rotateZ(Mth.PI).rotateX(0.10F),
                        null,
                        Math.round(x / scale),
                        Math.round(y / scale),
                        Math.round((x + width) / scale),
                        Math.round((y + height) / scale));
    }

    /** Whether there is room for them beside the buttons. */
    static boolean fits(int width, int height) {
        return width / 2 - BUTTONS >= across(height);
    }

    private static int tall(int height) {
        return Math.round(height * 0.86F);
    }

    private static int across(int height) {
        return Math.round(tall(height) * 0.5F);
    }

    /** What they look like now. */
    public PlayerSkin skin() {
        return Worn.of(skin.get());
    }

    public String name() {
        return name.getString();
    }

    void draw(GuiGraphicsExtractor graphics, int width, int height, Act act, float moment) {
        int tall = tall(height);
        int middle = width / 2 + BUTTONS + (width / 2 - BUTTONS) / 2;
        float near = act.near(moment);
        float ground = height * (0.90F + 0.36F * near + act.shake(moment));
        float feet = ground - height * act.lift(moment);
        float size = tall * (0.66F + 0.34F * near) * act.size(moment);
        float seconds = Util.getMillis() % 1_000_000 / 1000F;
        float scale = Minecraft.getInstance().getWindow().getGuiScale();

        Canvas canvas = Canvas.begin(graphics);
        act.behind(canvas, moment, middle * scale, ground * scale, feet * scale, height * scale, seconds);
        canvas.end();
        if (act.there(moment)) {
            PlayerSkin now = skin();
            Model.Simple model = now.model() == PlayerModelType.SLIM ? slim : wide;
            act.pose(model.root(), moment, seconds);
            // With the arms open, or in the air, it takes more room.
            boolean still = moment >= act.end;
            int half = still ? across(height) / 2 : Math.round(tall * 0.62F);
            int above = still ? 0 : Math.round(tall * 0.30F);
            // The game places it on whole units, and the model takes what is left.
            int bottom = Mth.floor(feet);
            float bigger = 0.97F * size / MODEL;
            // Its picture has the feet below, so what is under them has to be moved up inside of it.
            int below = still ? 0 : above;
            model.root().y += (feet - bottom) * 16 / bigger - below * 16 / bigger;
            int x = middle + Math.round(height * act.aside(moment));
            float from = act.from(moment);
            float until = act.until(moment);
            boolean whole = from <= 0 && until >= 1;
            if (!whole) {
                graphics.enableScissor(
                        x - half,
                        Math.round(feet - size * 0.93F * until),
                        x + half,
                        Math.round(feet - size * from) + 2);
            }
            graphics.skin(
                    model,
                    now.body().texturePath(),
                    bigger,
                    -4 - 6 * (1 - near) - Scene.lookUp() * 6 * near,
                    22 + act.turned(moment) + 12 * (1 - near) - Scene.look() * 26 * near,
                    -MODEL / 2,
                    x - half,
                    bottom - tall - above + below,
                    x + half,
                    bottom + below);
            if (!whole) {
                graphics.disableScissor();
            }
        }
        canvas = Canvas.begin(graphics);
        act.before(canvas, moment, middle * scale, ground * scale, feet * scale, height * scale, seconds);
        canvas.end();
        if (near > 0) {
            graphics.fillGradient(0, height - height / 3, width, height, 0, faint(SHADE, near));
            Font font = Minecraft.getInstance().font;
            graphics.text(
                    font,
                    name,
                    middle - font.width(name) / 2,
                    Math.round(height * 0.4F) - 12,
                    faint(Colors.TEXT, Math.clamp(3 * near - 2, 0.02F, 1)));
        }
    }

    private static int faint(int color, float part) {
        return Math.round((color >>> 24) * part) << 24 | color & 0xFFFFFF;
    }
}
