// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Icon;
import java.util.regex.Pattern;

/** Leaves out of the chat what Hypixel says over and over. */
final class HypixelChat extends Module {
    private static final Pattern LOBBY = Pattern.compile(
            "^\\s*(>>>\\s*)?\\[[^]]+] \\w{1,16} (joined|slid into|spooked into) the lobby!(\\s*<<<)?\\s*$");
    private static final Pattern FINDS =
            Pattern.compile("^\\S*\\s?(\\[[^]]+] )?\\w{1,16} (has )?found an? .*Mystery Box!?.*$");
    private static final Pattern FRIENDS =
            Pattern.compile("^(Friend|Guild) > (\\[[^]]+] )?\\w{1,16} (joined|left)\\.$");
    private static final Pattern PRIZES =
            Pattern.compile("^\\s*\\+[\\d,]+ (Karma|coins|tokens|\\w+ Experience|SkyWars Experience)!?( \\(.*\\))?$");

    private final Toggle lobby = has(new Toggle("hypixel_lobby", true));
    private final Toggle finds = has(new Toggle("hypixel_finds", true));
    private final Toggle friends = has(new Toggle("hypixel_friends", false));
    private final Toggle prizes = has(new Toggle("hypixel_prizes", true));

    HypixelChat() {
        super("hypixel_chat", Icon.NO_TALK, Category.HYPIXEL);
    }

    boolean hides(String text) {
        return lobby.on() && LOBBY.matcher(text).matches()
                || finds.on() && FINDS.matcher(text).matches()
                || friends.on() && FRIENDS.matcher(text).matches()
                || prizes.on() && PRIZES.matcher(text).matches();
    }
}
