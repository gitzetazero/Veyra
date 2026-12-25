// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.visual.Live;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

/** The camera behind the player: how far, to which side, and how softly it follows. */
public final class Follow extends Live {
    private static final double JUMP = 6;

    private final Level away = has(new Level("distance", 4, 1, 8, 1, " m"));
    private final Level side = has(new Level("shoulder", 0, -100, 100, 10, " %"));
    private final Level soft = has(new Level("soft", 50, 0, 100, 10, " %"));
    private Vec3 at = Vec3.ZERO;
    private float turn;
    private float lean;
    private long when;

    Follow() {
        super("follow", Icon.FOLLOW, Category.CAMERA);
    }

    /** How far the camera wants to be, instead of the game's four blocks. */
    public float away(float usual) {
        return on() ? usual * away.value() / 4 : usual;
    }

    /** How far to the right it may go. Negative is to the left. */
    public float side() {
        return on() ? side.part() * 1.2F : 0;
    }

    /** Where the camera looks from, a little behind the player. */
    public Vec3 place(Vec3 wanted, float kept) {
        at = at.distanceTo(wanted) > JUMP ? wanted : wanted.lerp(at, kept);
        return at;
    }

    /** Where it looks to. */
    public float turn(float wanted, float kept) {
        turn = wanted - Mth.wrapDegrees(wanted - turn) * kept;
        return turn;
    }

    public float lean(float wanted, float kept) {
        lean = wanted - (wanted - lean) * kept;
        return lean;
    }

    /** What is left of the last place after the time that has gone by. */
    public float kept() {
        long now = Util.getNanos();
        float passed = (now - when) / 1e9F;
        when = now;
        if (!on() || soft.value() == 0 || passed > 0.25F) {
            return 0;
        }
        return (float) Math.exp(-passed * Mth.lerp(soft.part(), 40, 7));
    }
}
