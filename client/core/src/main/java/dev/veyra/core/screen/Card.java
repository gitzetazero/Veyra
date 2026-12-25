// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import dev.veyra.core.visual.Glow;
import java.util.function.BooleanSupplier;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A module in the menu: press it to see how to change it. */
final class Card extends Press {
    static final int HIGH = 72;
    private static final int SPACE = 14;
    private static final int COVER = 44;
    private static final int STAR = 26;

    final Module module;
    /** Its switch and its star, which are pressed by themselves. */
    final Knob knob;

    final Star star;
    private final Label name;
    private final Label about;
    private final Motion over = new Motion(120, false);
    private final Motion on;
    private final Motion chosen = new Motion(200, false);
    private final Motion shown = new Motion(200, false);
    private final BooleanSupplier open;
    private final Runnable action;
    /** Where it is now, from the first card, and where it goes. */
    private float x;

    private float y;
    private float width;
    private float toX;
    private float toY;
    private float toWidth;
    private boolean wanted;

    Card(Module module, BooleanSupplier open, Runnable action) {
        super(module.name(), action);
        this.module = module;
        this.open = open;
        this.action = action;
        name = new Label(Type.TITLE, module.name().getString());
        about = new Label(Type.NOTE, module.about().getString());
        on = new Motion(260, module.on());
        knob = new Knob(
                Component.translatable("veyra.modules.turn", module.name()),
                module::on,
                () -> Modules.turn(module, !module.on()));
        star = new Star();
    }

    /** Where it has to be, in pixels from the first card. */
    void go(int wantedX, int wantedY, int wantedWidth) {
        toX = wantedX;
        toY = wantedY;
        toWidth = wantedWidth;
        if (shown.smooth() == 0) {
            snap();
        }
        wanted = true;
    }

    void snap() {
        x = toX;
        y = toY;
        width = toWidth;
    }

    void hide() {
        wanted = false;
    }

    /** `follow` is how much of the way that is left it does now. */
    void move(float follow, int originX, int originY, int height, float unit) {
        shown.go(wanted);
        x += (toX - x) * follow;
        y += (toY - y) * follow;
        width += (toWidth - width) * follow;
        setVisible(shown.smooth() > 0);
        active = wanted;
        // New ones come from a little lower.
        int rise = Math.round((1 - shown.smooth()) * 10 * unit);
        put(originX + Math.round(x), originY + Math.round(y) + (wanted ? rise : 0), Math.round(width), height);
        int track = Math.round(Knob.WIDE * unit);
        knob.setVisible(isVisible());
        knob.active = wanted;
        knob.seen(shown.smooth());
        knob.put(left + wide - Math.round(SPACE * unit) - track, top + (high - track) / 2, track, track);
        star.setVisible(isVisible());
        star.active = wanted;
        int side = Math.round(STAR * unit);
        about.limit(knob.left - textLeft(unit) - Math.round(10 * unit));
        name.limit(knob.left - textLeft(unit) - side - Math.round(8 * unit));
        star.put(
                textLeft(unit) + name.width(unit) + Math.round(3 * unit),
                top + high / 2 - Math.round(11 * unit) - side / 2,
                side,
                side);
    }

    private int textLeft(float unit) {
        return left + Math.round((SPACE + COVER + 14) * unit);
    }

    @Override
    int radius() {
        return 10;
    }

    @Override
    float seen() {
        return shown.smooth();
    }

    @Override
    void draw(Canvas canvas) {
        over.go(isHovered() || knob.isHovered() || star.isHovered());
        on.go(module.on());
        chosen.go(open.getAsBoolean());
        float hover = over.smooth();
        float lit = on.smooth();
        Tint tint = module.tint();
        int one = tint == null ? Colors.TEXT : tint.at(0);
        int two = tint == null ? Colors.KNOB : tint.at(1);

        int edge = Colors.mix(Colors.mix(Colors.LINE, Colors.EDGE, Math.max(hover, lit)), one, 0.7F * chosen.smooth());
        int body = Colors.mix(Colors.ROW, Colors.RAISED, Math.min(1, 0.55F * hover + 0.75F * lit));
        canvas.round(left, top, wide, high, 10, body);
        int cover = canvas.px(COVER);
        int coverX = left + canvas.px(SPACE);
        int coverY = top + (high - cover) / 2;
        if (tint != null && lit > 0) {
            int far = canvas.px(150);
            Glow.within(
                    canvas,
                    Glow.Shape.DISC,
                    coverX + cover / 2F - far,
                    top + high / 2F - far,
                    2 * far,
                    left,
                    top,
                    wide,
                    high,
                    Glow.fade(one, 0.3F * lit),
                    Glow.fade(two, 0.3F * lit));
            canvas.notches(left, top, wide, high, 10, Colors.BACKGROUND);
        }
        canvas.ring(left, top, wide, high, 10, edge);
        int resting = Colors.mix(Colors.RAISED, Colors.EDGE, hover);
        canvas.round(coverX, coverY, cover, cover, 7, Colors.mix(resting, one, lit), Colors.mix(resting, two, lit));
        int inside = (cover - canvas.px(22)) / 2;
        canvas.icon(module.icon(), coverX + inside, coverY + inside, Colors.mix(Colors.MUTED, Colors.BACKGROUND, lit));
        int text = textLeft(canvas.unit());
        int middle = top + high / 2;
        canvas.text(name, text, middle - canvas.px(11), Colors.TEXT);
        canvas.text(about, text, middle + canvas.px(12), Colors.MUTED);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && isMouseOver(event.x(), event.y())) {
            action.run();
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_SPACE) {
            Modules.turn(module, !module.on());
            return true;
        }
        return super.keyPressed(event);
    }

    void between(Between place) {
        between(place.first, place.last);
        knob.between(place.first, place.last);
        star.between(place.first, place.last);
    }

    /** What is seen of the list, in pixels from the top of the screen. */
    record Between(int first, int last) {}

    /** Puts the module with the favourites. It is only there with the mouse near, or once it has been pressed. */
    final class Star extends Press {
        private final Motion near = new Motion(140, false);
        private final Motion full = new Motion(320, module.star());

        Star() {
            super(Component.translatable("veyra.modules.star", module.name()), () -> module.star(!module.star()));
        }

        @Override
        float seen() {
            return shown.smooth();
        }

        @Override
        void draw(Canvas canvas) {
            near.go(over.smooth() > 0 && (Card.this.isHovered() || isHovered() || knob.isHovered()) || isFocused());
            full.go(module.star());
            float here = Math.max(near.smooth(), full.smooth());
            if (here == 0) {
                return;
            }
            int color = Colors.mix(isHovered() ? Colors.TEXT : Colors.FAINT, 0xFFFFD36B, full.smooth());
            int side = canvas.px(16);
            canvas.icon(
                    module.star() ? Icon.STAR_FULL : Icon.STAR,
                    left + (wide - side) / 2,
                    top + (high - side) / 2,
                    Glow.fade(color, here));
        }
    }
}
