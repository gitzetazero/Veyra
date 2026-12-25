// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

/**
 * Where a module is on the screen: its distance to the nearest corner, in units of the interface. It stays by that
 * corner when the window changes its size.
 */
public record Place(boolean right, boolean bottom, float x, float y) {
    /** The nearest place that keeps the whole module on the screen. Every length is in units. */
    static Place at(float left, float top, float width, float height, float screenWidth, float screenHeight) {
        float x = Math.clamp(left, 0, Math.max(0, screenWidth - width));
        float y = Math.clamp(top, 0, Math.max(0, screenHeight - height));
        boolean right = x + width / 2 > screenWidth / 2;
        boolean bottom = y + height / 2 > screenHeight / 2;
        return new Place(right, bottom, right ? screenWidth - width - x : x, bottom ? screenHeight - height - y : y);
    }

    float left(float width, float screenWidth) {
        return Math.clamp(right ? screenWidth - width - x : x, 0, Math.max(0, screenWidth - width));
    }

    float top(float height, float screenHeight) {
        return Math.clamp(bottom ? screenHeight - height - y : y, 0, Math.max(0, screenHeight - height));
    }
}
