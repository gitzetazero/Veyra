// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.item.ItemStack;

/**
 * Draws VEYRA's interface in real pixels of the screen, so that letters and corners are sharp at every size. Everything
 * between {@link #begin} and {@link #end} is in pixels; {@link #px} turns units of the design into them.
 */
public final class Canvas {
    private static final int ITEM = 16;
    /** Distance from the top of a line of the game's text to the line under its letters. */
    private static final int BASELINE = 7;

    private static final Canvas SHARED = new Canvas();

    private Atlas atlas;
    private GuiGraphicsExtractor graphics;
    private float unit;
    private float alpha = 1;

    private Canvas() {}

    public static Canvas begin(GuiGraphicsExtractor graphics) {
        Canvas canvas = SHARED;
        Window window = Minecraft.getInstance().getWindow();
        float unit = Scale.of(window.getGuiScale(), window.getHeight());
        if (canvas.atlas == null || canvas.unit != unit) {
            if (canvas.atlas != null) {
                canvas.atlas.close();
            }
            canvas.atlas = new Atlas(unit);
            canvas.unit = unit;
        }
        canvas.graphics = graphics;
        canvas.alpha = 1;
        graphics.pose().pushMatrix();
        graphics.pose().scale(1F / window.getGuiScale());
        return canvas;
    }

    public void end() {
        graphics.pose().popMatrix();
    }

    public float unit() {
        return unit;
    }

    public int px(float units) {
        return Math.round(units * unit);
    }

    /** How visible everything drawn from now on is. */
    public void fade(float visible) {
        alpha = visible;
    }

    /** Makes everything drawn from now on this much fainter than it already was. */
    public void faint(float part) {
        alpha *= part;
    }

    public GuiGraphicsExtractor graphics() {
        return graphics;
    }

    /** How this colour is now, with everything that makes it fainter. */
    public int seen(int color) {
        return faded(color);
    }

    public void rect(int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + height, faded(color));
    }

    /** A rectangle with round corners. `radius` is in units and one of those in {@link Atlas}. */
    public void round(int x, int y, int width, int height, int radius, int color) {
        Atlas.Spot disc = atlas.disc(px(radius));
        int r = disc.size() / 2;
        int tint = faded(color);
        int right = x + width - r;
        int bottom = y + height - r;
        corner(disc, x, y, 0, 0, r, tint);
        corner(disc, right, y, r, 0, r, tint);
        corner(disc, x, bottom, 0, r, r, tint);
        corner(disc, right, bottom, r, r, r, tint);
        if (width > 2 * r) {
            graphics.fill(x + r, y, right, y + height, tint);
        }
        if (height > 2 * r) {
            graphics.fill(x, y + r, x + r, bottom, tint);
            graphics.fill(right, y + r, x + width, bottom, tint);
        }
    }

    /** From one colour at the top to another at the bottom. */
    public void rect(int x, int y, int width, int height, int above, int below) {
        graphics.fillGradient(x, y, x + width, y + height, faded(above), faded(below));
    }

    /** With round corners and from one colour at the top to another at the bottom. */
    public void round(int x, int y, int width, int height, int radius, int above, int below) {
        Atlas.Spot disc = atlas.disc(px(radius));
        int r = disc.size() / 2;
        int first = faded(above);
        int last = faded(below);
        int right = x + width - r;
        int bottom = y + height - r;
        corner(disc, x, y, 0, 0, r, first);
        corner(disc, right, y, r, 0, r, first);
        corner(disc, x, bottom, 0, r, r, last);
        corner(disc, right, bottom, r, r, r, last);
        if (width > 2 * r) {
            graphics.fill(x + r, y, right, y + r, first);
            graphics.fill(x + r, bottom, right, y + height, last);
        }
        if (height > 2 * r) {
            graphics.fillGradient(x, y + r, x + width, bottom, first, last);
        }
    }

    /** How thick the lines around things are, in pixels. */
    public int line() {
        return Atlas.line(unit);
    }

    /** A line inside the edge of a round rectangle, just as thick in the corners as in the sides. */
    public void ring(int x, int y, int width, int height, int radius, int color) {
        ring(x, y, width, height, radius, color, color);
    }

    /** The same, from one colour at the top to another at the bottom. */
    public void ring(int x, int y, int width, int height, int radius, int above, int below) {
        int thick = line();
        Atlas.Spot ring = atlas.ring(px(radius));
        int r = ring.size() / 2;
        int first = faded(above);
        int last = faded(below);
        int right = x + width - r;
        int bottom = y + height - r;
        corner(ring, x, y, 0, 0, r, first);
        corner(ring, right, y, r, 0, r, first);
        corner(ring, x, bottom, 0, r, r, last);
        corner(ring, right, bottom, r, r, r, last);
        graphics.fill(x + r, y, right, y + thick, first);
        graphics.fill(x + r, y + height - thick, right, y + height, last);
        graphics.fillGradient(x, y + r, x + thick, bottom, first, last);
        graphics.fillGradient(x + width - thick, y + r, x + width, bottom, first, last);
    }

    /** Covers the corners of a picture so that they look round. */
    public void notches(int x, int y, int width, int height, int color) {
        notches(x, y, width, height, 8, color);
    }

    public void notches(int x, int y, int width, int height, int radius, int color) {
        Atlas.Spot notch = atlas.notch(px(radius));
        int r = notch.size() / 2;
        int tint = faded(color);
        corner(notch, x, y, 0, 0, r, tint);
        corner(notch, x + width - r, y, r, 0, r, tint);
        corner(notch, x, y + height - r, 0, r, r, tint);
        corner(notch, x + width - r, y + height - r, r, r, r, tint);
    }

    public void icon(Icon icon, int x, int y, int color) {
        Atlas.Spot spot = atlas.icon(icon);
        image(spot.x(), spot.y(), spot.size(), x, y, faded(color));
    }

    /** Draws a line of text whose capitals are centred on `middle`. */
    public void text(Label label, int x, int middle, int color) {
        label.width(unit);
        int y = middle + label.drop();
        int larger = Math.max(1, label.larger());
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(larger);
        graphics.text(Minecraft.getInstance().font, label.line(), 0, -BASELINE, faded(color), false);
        graphics.pose().popMatrix();
    }

    public void item(ItemStack stack, int x, int y, int size) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale((float) size / ITEM);
        graphics.item(stack, 0, 0);
        graphics.pose().popMatrix();
    }

    /** Nothing outside this rectangle is drawn until {@link #anywhere}. */
    public void only(int x, int y, int width, int height) {
        graphics.enableScissor(x, y, x + width, y + height);
    }

    public void anywhere() {
        graphics.disableScissor();
    }

    private void corner(Atlas.Spot disc, int x, int y, int u, int v, int size, int color) {
        image(disc.x() + u, disc.y() + v, size, x, y, color);
    }

    private void image(int u, int v, int size, int x, int y, int color) {
        graphics.blit(GuiPipeline.TEXTURED, Atlas.ID, x, y, u, v, size, size, atlas.side, atlas.side, color);
    }

    private int faded(int color) {
        return alpha == 1 ? color : Math.round((color >>> 24) * alpha) << 24 | color & 0xFFFFFF;
    }
}
