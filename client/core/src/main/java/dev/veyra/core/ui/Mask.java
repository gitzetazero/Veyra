// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import java.util.ArrayList;
import java.util.List;

/** A square drawing with smooth edges: how much of each pixel is covered, from 0 to 1. */
record Mask(int size, float[] cover) {
    private static final int SAMPLES = 8;

    static Mask disc(int radius) {
        int size = radius * 2;
        float[] cover = new float[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double away = Math.hypot(x + 0.5 - radius, y + 0.5 - radius);
                cover[y * size + x] = (float) Math.clamp(radius - away + 0.5, 0, 1);
            }
        }
        return new Mask(size, cover);
    }

    /** The line around a disc, inside it. */
    static Mask ring(int radius, int line) {
        int size = radius * 2;
        float[] cover = new float[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double away = Math.hypot(x + 0.5 - radius, y + 0.5 - radius);
                cover[y * size + x] =
                        (float) (Math.clamp(radius - away + 0.5, 0, 1) - Math.clamp(radius - line - away + 0.5, 0, 1));
            }
        }
        return new Mask(size, cover);
    }

    /** What this one leaves uncovered. */
    Mask opposite() {
        float[] rest = new float[cover.length];
        for (int i = 0; i < rest.length; i++) {
            rest[i] = 1 - cover[i];
        }
        return new Mask(size, rest);
    }

    /** Lines with round ends. `scale` is the pixels that one unit of the drawing takes. */
    static Mask lines(int size, List<List<float[]>> lines, float width, float scale) {
        float[] cover = new float[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double away = away(lines, (x + 0.5F) / scale, (y + 0.5F) / scale);
                cover[y * size + x] = (float) Math.clamp((width / 2 - away) * scale + 0.5, 0, 1);
            }
        }
        return new Mask(size, cover);
    }

    /** Filled shapes. */
    static Mask shapes(int size, List<List<float[]>> shapes, float scale) {
        float[] cover = new float[size * size];
        fill(cover, size, shapes, scale, 1);
        return new Mask(size, cover);
    }

    /** Adds shapes to a picture that is `wide` pixels wide. Where two of them are one inside the other there is a hole. */
    static void fill(float[] cover, int wide, List<List<float[]>> shapes, float scale, float strength) {
        int high = cover.length / wide;
        float share = strength / SAMPLES;
        for (int line = 0; line < high * SAMPLES; line++) {
            float y = (line + 0.5F) / SAMPLES / scale;
            double[] edges = shapes.stream()
                    .flatMapToDouble(shape -> crossings(shape, y).stream().mapToDouble(x -> x * scale))
                    .sorted()
                    .toArray();
            for (int i = 0; i + 1 < edges.length; i += 2) {
                int row = line / SAMPLES * wide;
                int last = Math.min(wide - 1, (int) edges[i + 1]);
                for (int x = Math.max(0, (int) edges[i]); x <= last; x++) {
                    double part = Math.min(x + 1, edges[i + 1]) - Math.max(x, edges[i]);
                    cover[row + x] += (float) Math.max(0, part) * share;
                }
            }
        }
    }

    private static double away(List<List<float[]>> lines, float x, float y) {
        double nearest = Double.MAX_VALUE;
        for (List<float[]> line : lines) {
            for (int i = 1; i < line.size(); i++) {
                float[] a = line.get(i - 1);
                float[] b = line.get(i);
                float dx = b[0] - a[0];
                float dy = b[1] - a[1];
                float length = dx * dx + dy * dy;
                float along = length == 0 ? 0 : Math.clamp(((x - a[0]) * dx + (y - a[1]) * dy) / length, 0, 1);
                nearest = Math.min(nearest, Math.hypot(x - a[0] - along * dx, y - a[1] - along * dy));
            }
        }
        return nearest;
    }

    /** Where the edge of a closed shape is at the height `y`. */
    private static List<Float> crossings(List<float[]> shape, float y) {
        List<Float> found = new ArrayList<>();
        for (int i = 0; i < shape.size(); i++) {
            float[] a = shape.get(i);
            float[] b = shape.get((i + 1) % shape.size());
            if (a[1] > y != b[1] > y) {
                found.add((b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0]);
            }
        }
        return found;
    }
}
