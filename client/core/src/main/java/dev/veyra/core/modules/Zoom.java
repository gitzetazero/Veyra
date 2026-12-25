// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.VeyraClient;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Motion;
import net.minecraft.network.chat.Component;

/** Looks closer while its key is held. */
public final class Zoom extends Module {
    private final Level closer = has(new Level("closer", 4, 2, 10, 1, "×"));
    private final Motion motion = new Motion(180, false);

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
        motion.go(VeyraClient.ZOOM.isDown());
        return 1 + (1F / closer.value() - 1) * motion.smooth();
    }
}
