// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.VeyraClient;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Motion;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Looks closer while its key is held. */
public final class Zoom extends Module {
    private static final float STEP = 1.2F;
    private static final float MOST = 40;

    private final Level closer = has(new Level("closer", 4, 2, 10, 1, "×"));
    private final Toggle wheel = has(new Toggle("wheel", true));
    private final Motion motion = new Motion(180, false);

    /** How much the wheel has changed it, and what is seen of that. */
    private float more = 1;

    private float seen = 1;
    private long last;

    Zoom() {
        super("zoom", Icon.ZOOM, Category.CAMERA);
    }

    @Override
    public Component about() {
        return Component.translatable("veyra.module.zoom.about", VeyraClient.ZOOM.getTranslatedKeyMessage());
    }

    /** Part of the usual angle that is seen now: 1 without zoom. */
    public float view() {
        if (!on()) {
            return 1;
        }
        boolean down = VeyraClient.ZOOM.isDown();
        if (down && !motion.on()) {
            more = 1;
            seen = 1;
        }
        motion.go(down);
        long now = Util.getMillis();
        seen += (more - seen) * (1 - (float) Math.exp(-Math.min(200, now - last) / 60.0));
        last = now;
        return 1 + (1F / (closer.value() * seen) - 1) * motion.smooth();
    }

    /** The wheel, while the key is held: whether it was for this. */
    public boolean scroll(double way) {
        if (!on() || !wheel.on() || !VeyraClient.ZOOM.isDown() || way == 0) {
            return false;
        }
        more = Math.clamp(more * (way > 0 ? STEP : 1 / STEP), 1F / closer.value(), MOST / closer.value());
        return true;
    }
}
