// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import com.mojang.blaze3d.platform.NativeImage;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Picture;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.visual.Paint;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/** How the player sees their own body: its skin, its size and what covers it. */
public final class Looks extends Module {
    private static final int SIDE = 64;

    private final Picture picture = has(new Picture("skin", "skin"));
    private final Choice arms = has(new Choice("arms", "same", "wide", "slim"));
    private final Level size = has(new Level("size", 100, 40, 160, 10, " %"));
    private final Toggle bare = has(new Toggle("no_armor", true));
    private final Toggle nobody = has(new Toggle("nobodys_armor", false));
    private final Toggle headless = has(new Toggle("headless", false));
    private int read = -1;
    private ClientAsset.@Nullable Texture texture;

    public Looks() {
        super("looks", Icon.LOOKS, Category.BODY);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        Person.live(canvas, x, y, width, height, 0.82F * Math.min(1.1F, size.part()), 18, this);
    }

    boolean headless() {
        return headless.on();
    }

    boolean nobodysArmor() {
        return nobody.on();
    }

    void dress(AvatarRenderState state) {
        if (read != picture.version()) {
            read = picture.version();
            texture = paint();
        }
        PlayerSkin skin = state.skin;
        PlayerModelType model = switch (arms.index()) {
            case 1 -> PlayerModelType.WIDE;
            case 2 -> PlayerModelType.SLIM;
            default -> skin.model();
        };
        if (texture != null || model != skin.model()) {
            state.skin = new PlayerSkin(
                    texture == null ? skin.body() : texture, skin.cape(), skin.elytra(), model, skin.secure());
        }
        state.scale *= size.part();
        if (bare.on()) {
            Own.bare(state);
        }
        if (headless.on()) {
            state.headEquipment = net.minecraft.world.item.ItemStack.EMPTY;
        }
    }

    /** Skins from before 1.8 have half the height: their left side is the right one in a mirror. */
    private ClientAsset.@Nullable Texture paint() {
        NativeImage image = Paint.read(picture.file());
        if (image == null) {
            return null;
        }
        if (image.getWidth() < SIDE
                || image.getWidth() != image.getHeight() && image.getWidth() != 2 * image.getHeight()) {
            image.close();
            return null;
        }
        if (image.getWidth() == 2 * image.getHeight()) {
            image = whole(image);
        }
        Identifier id = Paint.put("skin", image);
        return new ClientAsset.ResourceTexture(id, id);
    }

    /** A skin as they are now, whatever it was. */
    public static NativeImage modern(NativeImage image) {
        return image.getWidth() == 2 * image.getHeight() ? whole(image) : image;
    }

    private static NativeImage whole(NativeImage old) {
        int unit = old.getWidth() / SIDE;
        NativeImage image = new NativeImage(old.getWidth(), old.getWidth(), true);
        try (old) {
            for (int y = 0; y < old.getHeight(); y++) {
                for (int x = 0; x < old.getWidth(); x++) {
                    image.setPixel(x, y, old.getPixel(x, y));
                }
            }
            limb(old, image, unit, 0, 16, 16, 48);
            limb(old, image, unit, 40, 16, 32, 48);
        }
        return image;
    }

    /** The front, the back and the ends of a limb turn around, and its two sides change places. */
    private static void limb(NativeImage from, NativeImage to, int unit, int x, int y, int toX, int toY) {
        int[][] faces = {
            {4, 0, 4, 4, 4, 0},
            {8, 0, 4, 4, 8, 0},
            {0, 4, 4, 12, 8, 4},
            {4, 4, 4, 12, 4, 4},
            {8, 4, 4, 12, 0, 4},
            {12, 4, 4, 12, 12, 4}
        };
        for (int[] face : faces) {
            int wide = face[2] * unit;
            for (int j = 0; j < face[3] * unit; j++) {
                for (int i = 0; i < wide; i++) {
                    int color = from.getPixel((x + face[0]) * unit + i, (y + face[1]) * unit + j);
                    to.setPixel((toX + face[4]) * unit + wide - 1 - i, (toY + face[5]) * unit + j, color);
                }
            }
        }
    }
}
