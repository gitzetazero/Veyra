// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import dev.veyra.core.VeyraClient;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.visual.Visuals;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Dances and gestures, from a wheel or by themselves after standing still for a while. */
public final class Emotes extends Module {
    private static final Emote[] ALL = Emote.values();

    private final Choice idle = has(new Choice(
            "emote",
            Arrays.stream(ALL)
                    .map(emote -> emote.name().toLowerCase(Locale.ROOT))
                    .toArray(String[]::new)));
    private final Toggle alone = has(new Toggle("alone", true));
    private final Level wait = has(new Level("wait", 20, 5, 120, 5, " s"));
    private final Toggle turn = has(new Toggle("watch", true));
    private final Stance stance = new Stance();
    private final Motion in = new Motion(260, false);
    private @Nullable Emote now;
    private float since;
    private float still;
    private boolean chosen;
    private @Nullable CameraType before;

    public Emotes() {
        super("emotes", Icon.EMOTES, Category.BODY);
    }

    @Override
    public Component about() {
        return Component.translatable("veyra.module.emotes.about", VeyraClient.EMOTES.getTranslatedKeyMessage());
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        Person.live(canvas, x, y, width, height, 0.74F, 18, this);
    }

    /** Whether the player is doing one. */
    boolean acts() {
        return now != null && in.smooth() > 0;
    }

    /** What the wheel is showing. */
    void show(Emote emote) {
        idle.choose(emote.ordinal());
    }

    void start(Emote emote) {
        begin(emote, true);
    }

    private void begin(Emote emote, boolean asked) {
        Minecraft client = Minecraft.getInstance();
        now = emote;
        since = Visuals.now();
        chosen = asked;
        in.go(true);
        if (turn.on() && asked && before == null && client.options.getCameraType() == CameraType.FIRST_PERSON) {
            before = client.options.getCameraType();
            client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
    }

    public void stop() {
        in.go(false);
        chosen = false;
        if (before != null) {
            Minecraft.getInstance().options.setCameraType(before);
            before = null;
        }
    }

    public void tick(Minecraft client, LocalPlayer player) {
        if (!on()) {
            if (now != null) {
                stop();
                now = null;
            }
            return;
        }
        boolean moves = player.input.hasForwardImpulse()
                || player.input.getMoveVector().lengthSquared() > 0
                || !player.onGround() && !player.getAbilities().flying
                || player.isSwinging()
                || player.isUsingItem()
                || player.hurtTime > 0
                || player.isCrouching();
        if (moves) {
            still = Visuals.now();
            if (now != null) {
                stop();
            }
        } else if (alone.on() && !in.on() && Visuals.now() - still > wait.value()) {
            begin(ALL[idle.index()], false);
        } else if (!chosen && in.on() && (!alone.on() || now != ALL[idle.index()])) {
            stop();
        }
        if (now != null && !in.on() && in.smooth() == 0) {
            now = null;
        }
        while (VeyraClient.EMOTES.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new Wheel(this));
            }
        }
    }

    void move(HumanoidModel<?> model, boolean pictured) {
        stance.clear();
        Emote emote = pictured || now == null ? ALL[idle.index()] : now;
        if (!pictured && now == null) {
            return;
        }
        emote.pose(stance, Visuals.now() - (pictured ? 0 : since));
        stance.put(model, pictured ? 1 : in.smooth(), true, false, 1, 1);
    }
}
