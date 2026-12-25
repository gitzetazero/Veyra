// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import net.minecraft.client.model.geom.builders.CubeDeformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How much a box of a model grows to every side. */
@Mixin(CubeDeformation.class)
public interface CubeDeformationAccessor {
    @Accessor("growX")
    float veyra$grow();
}
