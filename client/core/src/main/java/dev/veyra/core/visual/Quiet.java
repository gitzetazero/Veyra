// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Icon;
import net.minecraft.resources.Identifier;

/** Sounds of the world that some would rather not hear. None of them says where somebody is. */
public final class Quiet extends Module {
    private final Toggle caves = has(new Toggle("no_caves", true));
    private final Toggle rain = has(new Toggle("no_rain", false));
    private final Toggle thunder = has(new Toggle("no_thunder", false));
    private final Toggle portals = has(new Toggle("no_portals", true));
    private final Toggle water = has(new Toggle("no_flow", false));

    public Quiet() {
        super("quiet", Icon.QUIET, Category.WORLD);
    }

    public boolean hides(Identifier sound) {
        if (!on()) {
            return false;
        }
        String path = sound.getPath();
        return caves.on() && path.startsWith("ambient.") && !path.startsWith("ambient.underwater")
                || rain.on() && path.startsWith("weather.rain")
                || thunder.on() && path.startsWith("entity.lightning_bolt")
                || portals.on() && path.equals("block.portal.ambient")
                || water.on() && (path.equals("block.water.ambient") || path.equals("block.lava.ambient"));
    }
}
