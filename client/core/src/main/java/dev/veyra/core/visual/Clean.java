// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Icon;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/** Leaves out what comes between the player and the game. What a server uses to make it harder is not here. */
public final class Clean extends Live {
    private final Toggle fire = has(new Toggle("no_fire", true));
    private final Toggle water = has(new Toggle("no_water", true));
    private final Toggle shake = has(new Toggle("no_shake", true));
    private final Toggle edges = has(new Toggle("no_edges", true));
    private final Toggle totem = has(new Toggle("no_totem", false));
    private final Toggle smoke = has(new Toggle("no_explosions", false));
    private final Level particles = has(new Level("particles", 100, 0, 100, 5, " %"));

    public Clean() {
        super("clean", Icon.CLEAN, Category.CAMERA);
    }

    public boolean fire() {
        return on() && fire.on();
    }

    public boolean water() {
        return on() && water.on();
    }

    public boolean shake() {
        return on() && shake.on();
    }

    public boolean edges() {
        return on() && edges.on();
    }

    public boolean totem() {
        return on() && totem.on();
    }

    /** Whether one of the game's particles is one too many. */
    public boolean hides(ParticleOptions particle) {
        if (!on()) {
            return false;
        }
        if (smoke.on()
                && (particle.getType() == ParticleTypes.EXPLOSION
                        || particle.getType() == ParticleTypes.EXPLOSION_EMITTER)) {
            return true;
        }
        return particles.value() < 100 && ThreadLocalRandom.current().nextInt(100) >= particles.value();
    }
}
