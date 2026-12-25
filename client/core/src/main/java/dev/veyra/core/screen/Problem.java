// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** What the launcher could not do, in words. */
final class Problem {
    private Problem() {}

    static String say(String code) {
        String key = "veyra.problem." + code;
        return Component.translatable(Language.getInstance().has(key) ? key : "veyra.problem.failed")
                .getString();
    }
}
