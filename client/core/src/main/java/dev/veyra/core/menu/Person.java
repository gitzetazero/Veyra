// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import com.mojang.authlib.GameProfile;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Scene;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/** The player, standing at one side of the first screen and following the mouse. */
public final class Person {
    /** Height of the game's model, in blocks. */
    private static final float MODEL = 2.125F;

    /** The buttons in the middle and some air at both sides. */
    private static final int BUTTONS = 100 + 16;

    /** The feet are in the dark, as everything near the edge of the screen. */
    private static final int SHADE = 0xE0060A0E;

    private final Model.Simple wide;
    private final Model.Simple slim;
    private final Supplier<PlayerSkin> skin;
    private final Component name;

    public Person(Minecraft minecraft) {
        GameProfile profile = minecraft.getGameProfile();
        wide = new Model.Simple(
                minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
        slim = new Model.Simple(
                minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
        skin = minecraft.getSkinManager().createLookup(profile, false);
        name = Skin.title(Component.literal(minecraft.getUser().getName()));
    }

    private static @Nullable Person shared;

    /** The player standing in a picture, `tall` pixels high and with the feet at `ground`. */
    public static void stand(Canvas canvas, int middle, float ground, float tall, float turned) {
        Minecraft minecraft = Minecraft.getInstance();
        if (shared == null) {
            shared = new Person(minecraft);
        }
        PlayerSkin now = shared.skin.get();
        // This is drawn in a picture of its own, which goes by the game's units.
        float scale = minecraft.getWindow().getGuiScale();
        int half = Math.round(tall * 0.3F / scale);
        int x = Math.round(middle / scale);
        canvas.graphics()
                .skin(
                        now.model() == PlayerModelType.SLIM ? shared.slim : shared.wide,
                        now.body().texturePath(),
                        0.97F * tall / scale / MODEL,
                        -4,
                        turned,
                        -MODEL / 2,
                        x - half,
                        Math.round((ground - tall) / scale),
                        x + half,
                        Math.round(ground / scale));
    }

    /** `way` goes from 0, out of the screen, to 1. */
    public void draw(GuiGraphicsExtractor graphics, int width, int height, float way) {
        int tall = Math.round(height * 0.86F);
        int across = Math.round(tall * 0.5F);
        int free = width / 2 - BUTTONS;
        if (free < across) {
            return;
        }
        int middle = width / 2 + BUTTONS + free / 2;
        int top = Math.round(height * 0.4F + (1 - way) * height * 0.6F);
        PlayerSkin now = skin.get();
        graphics.skin(
                now.model() == PlayerModelType.SLIM ? slim : wide,
                now.body().texturePath(),
                0.97F * tall / MODEL,
                -4 - Scene.lookUp() * 6,
                22 - Scene.look() * 26,
                -MODEL / 2,
                middle - across / 2,
                top,
                middle + across / 2,
                top + tall);
        graphics.fillGradient(0, height - height / 3, width, height, 0, SHADE);
        Font font = Minecraft.getInstance().font;
        graphics.text(font, name, middle - font.width(name) / 2, top - 12, Colors.TEXT);
    }
}
