// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;

/** What VEYRA calls itself where people read it. */
public final class Named {
    /** The oldest version of the servers that it joins. The launcher says the same. */
    private static final String SINCE = "1.8.8";

    private Named() {}

    /** Itself, its version and the ones of Minecraft that it plays with. */
    public static String whole() {
        String version = FabricLoader.getInstance()
                .getModContainer(VeyraClient.ID)
                .orElseThrow()
                .getMetadata()
                .getVersion()
                .getFriendlyString();
        return "Veyra " + version + " · Minecraft " + SINCE + " – "
                + SharedConstants.getCurrentVersion().name();
    }
}
