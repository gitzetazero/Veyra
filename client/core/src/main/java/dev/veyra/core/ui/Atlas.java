// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.veyra.core.VeyraClient;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** One small image with every shape of the interface, so that the game draws them all at once. */
final class Atlas {
    static final Identifier ID = VeyraClient.id("shapes");
    /** Side of the image in units of the interface. */
    private static final int ROOM = 352;

    static final int[] RADII = {2, 4, 5, 6, 7, 8, 9, 10, 12};
    private static final int WHITE = 0xFFFFFF;

    /** Where a shape is in the image. */
    record Spot(int x, int y, int size) {}

    private final Map<Integer, Spot> discs = new HashMap<>();
    /** The corners of the lines around things, and also the ones that a picture has to lose to look round. */
    static final int[] EDGES = {7, 8, 10};

    private final Map<Integer, Spot> rings = new HashMap<>();
    private final Map<Integer, Spot> notches = new HashMap<>();
    private final Map<Icon, Spot> icons = new EnumMap<>(Icon.class);
    /** Side of the image in pixels. */
    final int side;

    private final TextureResources texture;

    Atlas(float unit) {
        Map<Spot, Mask> placed = new LinkedHashMap<>();
        side = side(unit);
        Shelf shelf = new Shelf(side);
        for (int radius : RADII) {
            Mask mask = Mask.disc(Math.round(radius * unit));
            Spot spot = shelf.place(mask.size());
            discs.put(mask.size() / 2, spot);
            placed.put(spot, mask);
        }
        for (int edge : EDGES) {
            int radius = Math.round(edge * unit);
            Mask ring = Mask.ring(radius, line(unit));
            Mask corners = Mask.disc(radius).opposite();
            rings.put(radius, shelf.place(ring.size()));
            notches.put(radius, shelf.place(corners.size()));
            placed.put(rings.get(radius), ring);
            placed.put(notches.get(radius), corners);
        }
        for (Icon icon : Icon.values()) {
            Mask mask = icon.draw(unit);
            Spot spot = shelf.place(mask.size());
            icons.put(icon, spot);
            placed.put(spot, mask);
        }
        try (NativeImage image = new NativeImage(side, side, true)) {
            placed.forEach((spot, mask) -> paint(image, spot, mask));
            texture = TextureResources.from2dImage(ID::toString, image);
        }
        Minecraft.getInstance().getTextureManager().registerProvider(ID, new ExternalTextureProvider(texture));
    }

    static int side(float unit) {
        return Math.round(ROOM * unit);
    }

    /** How thick the lines around things are, in pixels. */
    static int line(float unit) {
        return Math.max(1, Math.round(0.75F * unit));
    }

    Spot disc(int radius) {
        return find(discs, radius);
    }

    private static Spot find(Map<Integer, Spot> all, int radius) {
        Spot spot = all.get(radius);
        if (spot == null) {
            // A corner that is a little different is better than a game that closes.
            int nearest = all.keySet().stream()
                    .min(Comparator.comparingInt(one -> Math.abs(one - radius)))
                    .orElseThrow();
            spot = all.get(nearest);
        }
        return spot;
    }

    Spot notch(int radius) {
        return find(notches, radius);
    }

    Spot ring(int radius) {
        return find(rings, radius);
    }

    Spot icon(Icon icon) {
        return icons.get(icon);
    }

    void close() {
        Minecraft.getInstance().getTextureManager().release(ID);
        texture.close();
    }

    private static void paint(NativeImage image, Spot spot, Mask mask) {
        for (int i = 0; i < mask.cover().length; i++) {
            int alpha = Math.round(mask.cover()[i] * 255);
            image.setPixel(spot.x() + i % spot.size(), spot.y() + i / spot.size(), alpha << 24 | WHITE);
        }
    }

    /** Puts squares side by side, in rows. */
    static final class Shelf {
        private final int side;
        private int x;
        private int y;
        private int tallest;

        Shelf(int side) {
            this.side = side;
        }

        Spot place(int size) {
            if (x + size > side) {
                x = 0;
                y += tallest + 1;
                tallest = 0;
            }
            if (y + size > side) {
                throw new IllegalStateException("The shapes do not fit");
            }
            Spot spot = new Spot(x, y, size);
            x += size + 1;
            tallest = Math.max(tallest, size);
            return spot;
        }
    }
}
