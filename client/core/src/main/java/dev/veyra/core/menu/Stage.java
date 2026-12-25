// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import com.mojang.blaze3d.platform.Window;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Who is in the first screen, and how they come and go. It is the same each time that the screen opens. */
public final class Stage {
    static final List<Act> COMING = List.of(new Landing(), new Portal(), new Storm(), new Flip(), new Hologram());
    static final List<Act> GOING = List.of(new Leap(), new Fade());

    /** The name of the client is heard when the first entrance is about to end. */
    private static final float NAME = 250;

    private static final Ready READY = new Ready();

    private static @Nullable Person person;
    /** Who comes when `person` has left. */
    private static @Nullable Person next;

    /** What is happening. Nothing, before the first entrance. */
    private static @Nullable Act act;

    private static long began;
    private static boolean named;

    /** For tests, whose window nobody looks at. */
    public static boolean alone;

    private Stage() {}

    /** The account is another one: who is here leaves, and the other comes. */
    public static void change() {
        Person other = new Person(Minecraft.getInstance());
        if (act == null || person == null) {
            person = other;
        } else {
            next = other;
        }
    }

    /** The player of the first screen, for the button with their face. */
    public static Person person() {
        if (person == null) {
            person = new Person(Minecraft.getInstance());
        }
        return person;
    }

    /** Whether somebody is on their way. */
    public static boolean moves() {
        return act != null && (next != null || GOING.contains(act) || moment() < act.end);
    }

    private static float moment() {
        return Util.getMillis() - began - Chime.EARLY;
    }

    private static void begin(Act what) {
        act = what;
        // Who leaves does it at once.
        began = Util.getMillis() - (GOING.contains(what) ? (long) Chime.EARLY : 0);
        Chime.play(what.sound);
    }

    private static Act any(List<Act> acts) {
        Act chosen = acts.get(ThreadLocalRandom.current().nextInt(acts.size()));
        // Two in a row are never the same.
        return chosen == act ? acts.get((acts.indexOf(chosen) + 1) % acts.size()) : chosen;
    }

    /** A moment of an entrance or an exit, for a picture. `part` goes from 0 to 1. */
    public static void show(GuiGraphicsExtractor graphics, int width, int height, String name, float part) {
        Stream.concat(COMING.stream(), GOING.stream())
                .filter(one -> one.sound.equals(name))
                .forEach(one -> person().draw(graphics, width, height, one, part * one.end));
    }

    public static void draw(GuiGraphicsExtractor graphics, int width, int height) {
        Person here = person();
        if (!Person.fits(width, height)) {
            return;
        }
        if (act == null) {
            Minecraft client = Minecraft.getInstance();
            Window window = client.getWindow();
            boolean watched = client.gui.overlay() == null && (alone || window.isFocused() && !window.isIconified());
            if (!READY.look(Util.getMillis(), watched, window.getWidth(), window.getHeight())) {
                return;
            }
            begin(any(COMING));
        } else if (GOING.contains(act)) {
            if (moment() > act.end) {
                if (next != null) {
                    person = next;
                    next = null;
                }
                here = person();
                begin(any(COMING));
            }
        } else if (next != null && moment() > 0) {
            begin(any(GOING));
        }
        float moment = moment();
        if (!named && !GOING.contains(act) && moment > act.end - NAME) {
            named = true;
            // It has to be heard at its time or not at all.
            if (moment < act.end + NAME) {
                Chime.play("name");
            }
        }
        here.draw(graphics, width, height, act, moment);
    }
}
