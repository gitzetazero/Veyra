// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** A sound of the player's own for each hit. */
public final class Ding extends Module {
    private static final List<Holder<SoundEvent>> ALL = List.of(
            SoundEvents.NOTE_BLOCK_BELL,
            Holder.direct(SoundEvents.AMETHYST_BLOCK_CHIME),
            Holder.direct(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP),
            SoundEvents.NOTE_BLOCK_HARP,
            Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP),
            SoundEvents.NOTE_BLOCK_PLING);

    /** What a hit sounds like after another one, going up. */
    private static final float[] SCALE = {1, 1.122F, 1.26F, 1.498F, 1.682F, 2};

    private final Choice sound = has(new Choice("ding", "bell", "glass", "pop", "harp", "orb", "pling"));
    private final Level volume = has(new Level("volume", 60, 10, 100, 5, " %"));
    private final Level tone = has(new Level("tone", 100, 50, 150, 5, " %"));
    private final Toggle climbs = has(new Toggle("climbs", true));
    private final Tint tint = new Tint(5);
    private float last;
    private int row;
    private int heard = -1;

    public Ding() {
        super("ding", Icon.SOUND, Category.HITS);
    }

    void hit() {
        float now = Visuals.now();
        row = climbs.on() && now - last < 1.6F ? Math.min(SCALE.length - 1, row + 1) : 0;
        last = now;
        play();
    }

    private void play() {
        float pitch = Math.clamp(tone.part() * SCALE[row], 0.5F, 2);
        Minecraft.getInstance()
                .getSoundManager()
                .play(SimpleSoundInstance.forUI(ALL.get(sound.index()), pitch, volume.part()));
    }

    /** It can be heard when another one is chosen. */
    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        if (heard != sound.index()) {
            if (heard >= 0) {
                row = 0;
                last = Visuals.now();
                play();
            }
            heard = sound.index();
        }
        float gone = Visuals.now() - last;
        float loud = 0.25F + 0.75F * (float) Math.exp(-3 * gone);
        int bars = 25;
        for (int i = 0; i < bars; i++) {
            float at = (i + 0.5F) / bars;
            float shape = 1 - Math.abs(2 * at - 1);
            float wave = 0.35F + 0.65F * Math.abs(Mth.sin(i * 1.7F + Visuals.now() * 5) * Mth.sin(i * 0.6F));
            int high = Math.max(canvas.px(3), Math.round(height * 0.62F * shape * wave * loud));
            int wide = canvas.px(4);
            canvas.round(
                    x + Math.round(width * (0.1F + 0.8F * at)) - wide / 2,
                    y + (height - high) / 2,
                    wide,
                    high,
                    2,
                    tint.at(at));
        }
    }
}
