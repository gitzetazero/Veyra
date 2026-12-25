// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.Nullable;

/** Every screen of the game: VEYRA may put a window behind what it shows. */
public interface Framed {
    @Nullable
    ScreenRectangle veyra$frame();

    void veyra$frame(@Nullable ScreenRectangle frame);
}
