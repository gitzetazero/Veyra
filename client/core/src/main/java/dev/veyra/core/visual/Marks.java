// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import java.util.ArrayDeque;
import java.util.Deque;

/** Large shapes that open on the ground and go away. */
final class Marks {
    private static final int MOST = 24;

    private record Mark(
            Glow.Shape shape, double x, double y, double z, float born, float life, float size, int color) {}

    private final Deque<Mark> marks = new ArrayDeque<>();

    void add(Glow.Shape shape, double x, double y, double z, float now, float life, float size, int color) {
        if (marks.size() == MOST) {
            marks.removeFirst();
        }
        marks.addLast(new Mark(shape, x, y, z, now, life, size, color));
    }

    void clear() {
        marks.clear();
    }

    void draw(Glow glow, View view) {
        marks.removeIf(mark -> view.now() - mark.born >= mark.life || view.now() < mark.born);
        for (Mark mark : marks) {
            float gone = (view.now() - mark.born) / mark.life;
            float out = 1 - (1 - gone) * (1 - gone) * (1 - gone);
            int color = Glow.fade(mark.color, Math.min(1, 2.2F * (1 - gone)));
            float x = view.x(mark.x);
            float y = view.y(mark.y);
            float z = view.z(mark.z);
            switch (mark.shape) {
                // It opens inside its own square.
                case RIPPLE -> glow.ground(mark.shape, x, y, z, mark.size, gone, color);
                case BEAM -> beam(glow, view, x, y, z, mark.size, gone, color);
                default -> glow.ground(mark.shape, x, y, z, mark.size * (0.25F + 0.75F * out), 0.25F * out, color);
            }
        }
    }

    private static void beam(Glow glow, View view, float x, float y, float z, float size, float gone, int color) {
        float wide = size * 0.42F * (1 - gone) * (1 - gone);
        float high = 9 * (1 - (1 - gone) * (1 - gone) * (1 - gone) * (1 - gone));
        // It turns with the camera, always standing.
        float sx = view.side().x;
        float sz = view.side().z;
        float length = Math.max(0.001F, (float) Math.sqrt(sx * sx + sz * sz));
        sx *= wide / length;
        sz *= wide / length;
        glow.corner(Glow.Shape.BEAM, x - sx, y, z - sz, 0, 0, 0, color);
        glow.corner(Glow.Shape.BEAM, x + sx, y, z + sz, 1, 0, 0, color);
        glow.corner(Glow.Shape.BEAM, x + sx, y + high, z + sz, 1, 1, 0, color);
        glow.corner(Glow.Shape.BEAM, x - sx, y + high, z - sz, 0, 1, 0, color);
        glow.ground(Glow.Shape.RIPPLE, x, y, z, size, gone, color);
    }
}
