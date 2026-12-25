// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.VeyraClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/** What the player's comings and goings sound like, and the name of the client. `tools/entrances.mjs` makes them. */
public final class Chime {
    /** How long before an entrance its sound starts, in milliseconds. */
    static final float EARLY = 320;

    private static final float LOUD = 0.55F;

    private static final List<String> PLAYED = new ArrayList<>();

    private Chime() {}

    static void play(String name) {
        PLAYED.add(name);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(VeyraClient.id(name));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(sound), 1, LOUD));
    }

    /** The names of everything that has been heard. */
    public static List<String> played() {
        return List.copyOf(PLAYED);
    }
}
