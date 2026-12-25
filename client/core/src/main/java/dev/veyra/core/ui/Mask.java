// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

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
        for (int i = 0; i < cover.length * SAMPLES * SAMPLES; i++) {
            int sample = i % (SAMPLES * SAMPLES);
            int pixel = i / (SAMPLES * SAMPLES);
            float x = (pixel % size + (sample % SAMPLES + 0.5F) / SAMPLES) / scale;
            float y = (pixel / size + (sample / SAMPLES + 0.5F) / SAMPLES) / scale;
            if (shapes.stream().anyMatch(shape -> inside(shape, x, y))) {
                cover[pixel] += 1F / (SAMPLES * SAMPLES);
            }
        }
        return new Mask(size, cover);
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

    private static boolean inside(List<float[]> shape, float x, float y) {
        boolean inside = false;
        for (int i = 0; i < shape.size(); i++) {
            float[] a = shape.get(i);
            float[] b = shape.get((i + 1) % shape.size());
            if (a[1] > y != b[1] > y && x < (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0]) {
                inside = !inside;
            }
        }
        return inside;
    }
}
