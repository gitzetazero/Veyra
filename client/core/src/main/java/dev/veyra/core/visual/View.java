// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Vector3f;

/**
 * Who looks, from where and when.
 *
 * @param side sideways from the camera, one block long
 * @param up upwards from the camera, one block long
 * @param partial how much of the current tick has gone by
 * @param now seconds, for what moves by itself
 * @param step seconds since the last picture
 */
record View(
        Minecraft client,
        LocalPlayer player,
        double x,
        double y,
        double z,
        Vector3f side,
        Vector3f up,
        boolean own,
        float partial,
        float now,
        float step) {

    /** A place of the world as the camera sees it. */
    float x(double world) {
        return (float) (world - x);
    }

    float y(double world) {
        return (float) (world - y);
    }

    float z(double world) {
        return (float) (world - z);
    }

    static float part(float value) {
        return value - (float) Math.floor(value);
    }

    /** The one of all the copies of a place, one in each room, that is nearest to the camera. */
    static float near(float place, double camera, float room) {
        double away = place - camera;
        return (float) (away - room * Math.round(away / room));
    }

    /** A long shape from a place on, that turns around itself to be seen. */
    void streak(
            Glow glow,
            Glow.Shape shape,
            float px,
            float py,
            float pz,
            float dx,
            float dy,
            float dz,
            float wide,
            float moment,
            int from,
            int to) {
        Vector3f across = new Vector3f(dx, dy, dz).cross(px + dx / 2, py + dy / 2, pz + dz / 2);
        float length = across.length();
        if (length < 1e-4F) {
            return;
        }
        across.mul(wide / length);
        glow.corner(shape, px - across.x, py - across.y, pz - across.z, 0, 0, moment, from);
        glow.corner(shape, px + dx - across.x, py + dy - across.y, pz + dz - across.z, 1, 0, moment, to);
        glow.corner(shape, px + dx + across.x, py + dy + across.y, pz + dz + across.z, 1, 1, moment, to);
        glow.corner(shape, px + across.x, py + across.y, pz + across.z, 0, 1, moment, from);
    }

    /** A shape that always looks at the camera. */
    void facing(Glow glow, Glow.Shape shape, float px, float py, float pz, float size, float moment, int color) {
        glow.flat(
                shape,
                px,
                py,
                pz,
                side.x * size,
                side.y * size,
                side.z * size,
                up.x * size,
                up.y * size,
                up.z * size,
                moment,
                color);
    }

    /** A shape that turns with the camera but always stands on a place. */
    void standing(
            Glow glow,
            Glow.Shape shape,
            float px,
            float py,
            float pz,
            float wide,
            float high,
            float moment,
            int color) {
        float length = Math.max(0.001F, (float) Math.sqrt(side.x * side.x + side.z * side.z));
        float sx = side.x * wide / length;
        float sz = side.z * wide / length;
        glow.corner(shape, px - sx, py, pz - sz, 0, 0, moment, color);
        glow.corner(shape, px + sx, py, pz + sz, 1, 0, moment, color);
        glow.corner(shape, px + sx, py + high, pz + sz, 1, 1, moment, color);
        glow.corner(shape, px - sx, py + high, pz - sz, 0, 1, moment, color);
    }
}
