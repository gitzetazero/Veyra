// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The game's menus use VEYRA's letters. Texts that ask for a font of their own keep it. */
@Mixin(Font.class)
abstract class FontMixin {
    /** Measures thick letters. */
    @ModifyVariable(method = "lambda$new$0", at = @At("HEAD"), argsOnly = true)
    private Style veyra$measured(Style style) {
        return Skin.style(style);
    }

    @ModifyVariable(method = "getGlyphSource", at = @At("HEAD"), argsOnly = true)
    private FontDescription veyra$letters(FontDescription wanted) {
        if (!Skin.on() || !wanted.equals(FontDescription.DEFAULT)) {
            return wanted;
        }
        FontDescription own = Skin.font();
        return own == null ? wanted : own;
    }
}
