// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Icon;
import org.joml.Vector4f;

/** Something of light on the hands. {@link HandLens} draws them all together. */
abstract class HandGlow extends Live {
    private Tint tint;
    private Level strength;

    HandGlow(String id, Icon icon) {
        super(id, icon, Category.HANDS);
    }

    /** The options that all of them have, after their own. */
    final void colors(int first) {
        tint = has(new Tint(first));
        strength = has(Level.percent("strength"));
    }

    final Vector4f values(float more) {
        return new Vector4f(tint.at(0) & 0xFFFFFF, tint.at(1) & 0xFFFFFF, on() ? strength.part() : 0, more);
    }
}
