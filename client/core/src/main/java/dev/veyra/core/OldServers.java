// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.api.protocoltranslator.ProtocolTranslation;
import net.minecraft.SharedConstants;

/**
 * Servers of older versions. ViaFabricPlus speaks their language and brings back how the game was then, such as hitting
 * without waiting in 1.8. This makes it look at each server's version by itself.
 *
 * <p>Only for when that mod is there: nothing else may name this class before checking it.
 */
final class OldServers {
    private OldServers() {}

    static void start() {
        ProtocolTranslation versions = ViaFabricPlus.api().protocolTranslation();
        // Any other version is one that the player chose.
        if (versions.targetVersion().getOriginalVersion() == SharedConstants.getProtocolVersion()) {
            versions.setTargetVersion(ProtocolTranslation.AUTO_DETECT_VERSION);
        }
    }
}
