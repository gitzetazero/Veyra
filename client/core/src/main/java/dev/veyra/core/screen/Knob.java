// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Motion;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** A switch like the launcher's. */
final class Knob extends Press {
    static final int WIDE = 40;
    static final int HIGH = 24;
    private static final int DOT = 16;

    private final State state;
    private final Motion on;
    private float seen = 1;

    /** Whether what it turns is on. */
    interface State {
        boolean on();
    }

    Knob(Component name, State state, Runnable action) {
        super(name, action);
        this.state = state;
        on = new Motion(320, state.on());
    }

    void seen(float visible) {
        seen = visible;
    }

    @Override
    float seen() {
        return seen;
    }

    @Override
    void draw(Canvas canvas) {
        on.go(state.on());
        float color = on.smooth();
        int middle = top + high / 2;
        int track = canvas.px(WIDE);
        int height = canvas.px(HIGH / 2F) * 2;
        canvas.round(left, middle - height / 2, track, height, 12, Colors.mix(Colors.OFF, Colors.TEXT, color));
        int dot = canvas.px(DOT / 2F) * 2;
        int edge = (height - dot) / 2;
        int way = Math.round((track - dot - 2 * edge) * on.spring());
        canvas.round(
                left + edge + way,
                middle - dot / 2,
                dot,
                dot,
                DOT / 2,
                Colors.mix(Colors.KNOB, Colors.BACKGROUND, color));
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        Component now = state.on() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
        return Component.empty().append(getMessage()).append(": ").append(now);
    }
}
