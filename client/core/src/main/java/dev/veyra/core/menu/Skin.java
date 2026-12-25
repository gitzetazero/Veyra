// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.VeyraClient;
import dev.veyra.core.screen.Versions;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.multiplayer.WarningScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * How the game's own menus look with VEYRA. The menus stay as they are, with everything they do: only what they draw
 * changes, and only while one of them is being drawn or arranged.
 */
public final class Skin {
    /** Height of a window with a list, in units of the game's interface. */
    public static final int TALL = 300;

    /** Free space that is always left above and below a window. */
    private static final int MARGIN = 6;

    /** Scales of the interface that have their own letters. The build makes the same ones. */
    private static final int SMALLEST = 2;

    private static final int LARGEST = 10;

    private static final int RADIUS = 7;

    /** What most people came to a screen for. */
    private static final Set<String> MAIN = Set.of(
            "menu.singleplayer",
            "menu.returnToGame",
            "selectWorld.select",
            "selectServer.select",
            "gui.done",
            "gui.continue",
            "gui.proceed",
            "deathScreen.respawn");

    private static final ClassValue<Boolean> COVERED = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            String name = type.getName();
            boolean game = ours(type) || name.startsWith("net.minecraft.") || name.startsWith("com.mojang.");
            return game && NEVER.stream().noneMatch(never -> never.isAssignableFrom(type));
        }
    };

    /** Screens that are part of the world, with their own drawings, which stay as they are. */
    private static final Set<Class<?>> NEVER = Set.of(
            AbstractContainerScreen.class,
            AbstractSignEditScreen.class,
            BookEditScreen.class,
            BookSignScreen.class,
            BookViewScreen.class,
            ChatScreen.class,
            FriendsOverlayScreen.class,
            WinScreen.class);

    /** Screens that need the whole width. */
    private static final Set<Class<?>> WIDE =
            Set.of(AccessibilityOnboardingScreen.class, AdvancementsScreen.class, TelemetryInfoScreen.class);

    /** Questions and notices: a few things in the middle, without a window of their own. */
    private static final Set<Class<?>> BOXED =
            Set.of(ConfirmScreen.class, DisconnectedScreen.class, WarningScreen.class);

    private static final FontDescription[][] FONTS = new FontDescription[2][LARGEST + 1];
    private static final Map<Identifier, Paint> PAINTS = new HashMap<>();
    private static final Set<Identifier> HIDDEN = Set.of(
            game("textures/gui/menu_background.png"),
            game("textures/gui/inworld_menu_background.png"),
            game("textures/gui/menu_list_background.png"),
            game("textures/gui/inworld_menu_list_background.png"),
            game("textures/gui/tab_header_background.png"),
            game("textures/gui/header_separator.png"),
            game("textures/gui/inworld_header_separator.png"));
    private static final Set<Identifier> FOOT =
            Set.of(game("textures/gui/footer_separator.png"), game("textures/gui/inworld_footer_separator.png"));

    private static @Nullable Screen screen;
    private static boolean strong;
    private static int ink = Colors.TEXT;
    private static int sliderStart;

    /** Draws something in place of one of the game's pictures. Everything is in pixels of the screen. */
    private interface Paint {
        void draw(Canvas canvas, int x, int y, int width, int height);
    }

    static {
        for (int weight = 0; weight < FONTS.length; weight++) {
            for (int scale = SMALLEST; scale <= LARGEST; scale++) {
                FONTS[weight][scale] =
                        new FontDescription.Resource(VeyraClient.id("menu" + (weight == 0 ? 400 : 600) + "_" + scale));
            }
        }
        Paint nothing = (canvas, x, y, width, height) -> {};
        Paint panel = Skin::panel;
        paint("widget/button", round(Colors.RAISED));
        paint("widget/button_highlighted", round(Colors.OVER));
        paint("widget/button_disabled", round(Colors.LINE));
        paint("widget/slider", (canvas, x, y, width, height) -> slider(canvas, x, y, width, height, false));
        paint("widget/slider_highlighted", (canvas, x, y, width, height) -> slider(canvas, x, y, width, height, true));
        paint("widget/slider_handle", (canvas, x, y, width, height) -> filled(canvas, x + width, y, height, 0));
        paint(
                "widget/slider_handle_highlighted",
                (canvas, x, y, width, height) -> filled(canvas, x + width, y, height, 1));
        paint("widget/checkbox", box(Colors.RAISED, false));
        paint("widget/checkbox_highlighted", box(Colors.OVER, false));
        paint("widget/checkbox_selected", box(Colors.TEXT, true));
        paint("widget/checkbox_selected_highlighted", box(0xFFFFFFFF, true));
        paint("widget/text_field", (canvas, x, y, width, height) -> field(canvas, x, y, width, height, Colors.EDGE));
        paint(
                "widget/text_field_highlighted",
                (canvas, x, y, width, height) -> field(canvas, x, y, width, height, Colors.MUTED));
        paint("widget/scroller", (canvas, x, y, width, height) -> {
            int thin = canvas.px(4);
            canvas.round(x + (width - thin) / 2, y, thin, height, 2, Colors.OFF);
        });
        paint("widget/scroller_background", nothing);
        paint("widget/tab", nothing);
        paint("widget/tab_selected", nothing);
        paint("widget/tab_highlighted", round(Colors.ROW));
        paint("widget/tab_selected_highlighted", nothing);
        paint("popup/background", panel);
        paint("tooltip/background", (canvas, x, y, width, height) -> {
            // The game's picture has this much air around it.
            int air = 9 * Minecraft.getInstance().getWindow().getGuiScale();
            panel(canvas, x + air, y + air, width - 2 * air, height - 2 * air);
        });
        paint("tooltip/frame", nothing);
        icon("icon/language", Icon.LANGUAGE);
        icon("icon/accessibility", Icon.ACCESS);
        icon("friends/friends", Icon.FRIENDS);
        icon("pause_menu/other_players", Icon.PLAYERS);
        icon("pause_menu/bug", Icon.BUG);
        icon("pause_menu/feedback", Icon.NOTE);
    }

    private Skin() {}

    /** Starts drawing or arranging a screen. Whoever calls this gives back what it returns to {@link #leave}. */
    public static @Nullable Screen enter(Screen next) {
        Screen before = screen;
        screen = COVERED.get(next.getClass()) ? next : null;
        return before;
    }

    /** The same, for the screen that is about to be drawn. */
    public static @Nullable Screen draw(Screen next) {
        Screen before = enter(next);
        if (screen != null) {
            Opening.menu(next);
        }
        return before;
    }

    public static void leave(@Nullable Screen before) {
        screen = before;
    }

    /** A screen of VEYRA that is made like the ones of the game. */
    private static boolean ours(Class<?> type) {
        return type == Versions.class;
    }

    public static boolean on() {
        return screen != null;
    }

    /** Whether the game's usual arrangement goes inside a window of VEYRA. */
    public static boolean framed(@Nullable Screen which) {
        return which != null
                && (ours(which.getClass()) || which.getClass().getName().startsWith("net.minecraft."))
                && COVERED.get(which.getClass())
                && !WIDE.contains(which.getClass());
    }

    /** How far from the top and the bottom of the screen a window of this height is. */
    public static int inset(Screen which, int height) {
        return Math.max(MARGIN, (which.height - height) / 2);
    }

    /** The same for a window with tabs, on the screen that is open. */
    public static int tabInset() {
        Screen open = Minecraft.getInstance().gui.screen();
        return framed(open) ? inset(open, TALL) : 0;
    }

    /** VEYRA's letters for the game's menus, or nothing if the game's own have to be used. */
    public static @Nullable FontDescription font() {
        return screen == null ? null : letters(strong);
    }

    private static @Nullable FontDescription letters(boolean thick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.forceUnicodeFont().get()) {
            return null;
        }
        return FONTS[thick ? 1 : 0][Math.min(LARGEST, minecraft.getWindow().getGuiScale())];
    }

    /** Thick letters are drawn as such, instead of twice with a little space between them as the game does. */
    public static Style style(Style wanted) {
        if (screen == null || !wanted.isBold() || !wanted.getFont().equals(FontDescription.DEFAULT)) {
            return wanted;
        }
        FontDescription letters = letters(true);
        return letters == null ? wanted : wanted.withBold(false).withFont(letters);
    }

    public static boolean strong() {
        return strong;
    }

    public static boolean strong(boolean next) {
        boolean before = strong;
        strong = next;
        return before;
    }

    /** The name of a screen, in thicker letters. */
    public static Component title(Component name) {
        FontDescription letters = letters(true);
        return letters == null ? name : name.copy().withStyle(style -> style.withFont(letters));
    }

    public static boolean main(Component name) {
        if (!(name.getContents() instanceof TranslatableContents words)) {
            return false;
        }
        return MAIN.contains(words.getKey())
                || screen instanceof CreateWorldScreen && words.getKey().equals("selectWorld.create");
    }

    /** Draws a button without its words. `over` goes from 0 to 1 as the mouse arrives. */
    public static void button(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            boolean active,
            boolean main,
            boolean quiet,
            boolean chosen,
            float over,
            float visible) {
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        Canvas canvas = Canvas.begin(graphics);
        canvas.fade(visible);
        int left = x * scale;
        int top = y * scale;
        int wide = width * scale;
        int high = height * scale;
        if (chosen) {
            int edge = canvas.px(2);
            canvas.round(left - 2 * edge, top - 2 * edge, wide + 4 * edge, high + 4 * edge, 12, Colors.TEXT);
            canvas.round(left - edge, top - edge, wide + 2 * edge, high + 2 * edge, 9, Colors.BACKGROUND);
        }
        if (!active) {
            ink = Colors.FAINT;
        } else if (main) {
            ink = Colors.BACKGROUND;
        } else {
            ink = Colors.mix(Colors.KNOB, 0xFFFFFFFF, over);
        }
        if (quiet) {
            canvas.fade(visible * over);
            canvas.round(left, top, wide, high, RADIUS, Colors.RAISED);
        } else {
            int color = Colors.mix(Colors.RAISED, Colors.OVER, over);
            if (!active) {
                color = Colors.ROW;
            } else if (main) {
                color = Colors.mix(Colors.TEXT, 0xFFFFFFFF, over);
            }
            canvas.round(left, top, wide, high, RADIUS, color);
        }
        canvas.end();
    }

    /** Draws something in place of one of the game's pictures. Returns whether it did. */
    public static boolean replace(
            GuiGraphicsExtractor graphics, Identifier picture, int x, int y, int width, int height, int color) {
        Paint paint = PAINTS.get(picture);
        if (paint == null) {
            return false;
        }
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        Canvas canvas = Canvas.begin(graphics);
        canvas.fade((color >>> 24) / 255F);
        paint.draw(canvas, x * scale, y * scale, width * scale, height * scale);
        canvas.end();
        return true;
    }

    /** Leaves out the backgrounds of the game's menus. Returns whether the picture was one of them. */
    public static boolean hide(GuiGraphicsExtractor graphics, Identifier picture, int y) {
        if (HIDDEN.contains(picture)) {
            return true;
        }
        if (!FOOT.contains(picture)) {
            return false;
        }
        ScreenRectangle frame = screen instanceof Framed framed ? framed.veyra$frame() : null;
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        Canvas canvas = Canvas.begin(graphics);
        int left = frame == null ? 0 : frame.left() * scale;
        int wide = (frame == null ? graphics.guiWidth() : frame.width()) * scale;
        canvas.rect(left, y * scale, wide, Math.max(1, canvas.px(1)), Colors.LINE);
        canvas.end();
        return true;
    }

    /** Makes the game behind a menu darker and draws the menu's window, if it has one. */
    public static void backdrop(GuiGraphicsExtractor graphics, Screen which) {
        int dark = Math.round((Colors.DIM >>> 24) * Opening.dark()) << 24 | Colors.DIM & 0xFFFFFF;
        graphics.fill(0, 0, which.width, which.height, dark);
        ScreenRectangle frame = BOXED.stream().anyMatch(type -> type.isInstance(which))
                ? around(which)
                : ((Framed) which).veyra$frame();
        if (frame == null) {
            return;
        }
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        Opening.Shape shape = Opening.shape(frame);
        Canvas canvas = Canvas.begin(graphics);
        int left = Math.round(shape.left() * scale);
        int top = Math.round(shape.top() * scale);
        canvas.fade(Opening.solid());
        panel(canvas, left, top, Math.round(shape.width() * scale), Math.round(shape.height() * scale));
        if (which instanceof PauseScreen) {
            canvas.fade(Opening.way());
            int side = canvas.px(20);
            int x = left + 11 * scale;
            int y = top + 15 * scale - side / 2;
            canvas.icon(Icon.MARK_LEFT, x, y, Colors.TEXT);
            canvas.icon(Icon.MARK_RIGHT, x, y, Colors.TEXT & 0xFFFFFF | 0x80000000);
        }
        canvas.end();
    }

    /** A window around everything that a screen shows. */
    private static @Nullable ScreenRectangle around(Screen which) {
        int left = which.width;
        int top = which.height;
        int right = 0;
        int bottom = 0;
        for (GuiEventListener child : which.children()) {
            if (child instanceof AbstractWidget widget) {
                left = Math.min(left, widget.getX());
                top = Math.min(top, widget.getY());
                right = Math.max(right, widget.getX() + widget.getWidth());
                bottom = Math.max(bottom, widget.getY() + widget.getHeight());
            }
        }
        int air = 16;
        return right <= left
                ? null
                : new ScreenRectangle(left - air, top - air, right - left + 2 * air, bottom - top + 2 * air);
    }

    /** Greys of the game that are hard to read on VEYRA's background. */
    public static int readable(int color) {
        return switch (color & 0xFFFFFF) {
            case 0x555555 -> color & 0xFF000000 | 0x86898C;
            case 0x808080 -> color & 0xFF000000 | Colors.MUTED & 0xFFFFFF;
            default -> color;
        };
    }

    /** Marks a row of a list. */
    public static void row(
            GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean selected, boolean keyboard) {
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        Canvas canvas = Canvas.begin(graphics);
        int edge = canvas.px(2);
        if (keyboard) {
            canvas.round(x * scale, y * scale, width * scale, height * scale, RADIUS, Colors.TEXT);
        } else {
            edge = 0;
        }
        canvas.round(
                x * scale + edge,
                y * scale + edge,
                width * scale - 2 * edge,
                height * scale - 2 * edge,
                keyboard ? 5 : RADIUS,
                selected ? Colors.RAISED : Colors.ROW);
        canvas.end();
    }

    private static void panel(Canvas canvas, int x, int y, int width, int height) {
        canvas.round(x, y, width, height, 10, Colors.BACKGROUND);
        canvas.ring(x, y, width, height, 10, Colors.EDGE);
    }

    private static void slider(Canvas canvas, int x, int y, int width, int height, boolean chosen) {
        sliderStart = x;
        field(canvas, x, y, width, height, chosen ? Colors.TEXT : Colors.RAISED);
    }

    /** The part of a slider that is behind its handle. */
    private static void filled(Canvas canvas, int end, int y, int height, float over) {
        canvas.round(
                sliderStart, y, end - sliderStart, height, RADIUS, Colors.mix(Colors.OFF, Colors.FAINT, over * 0.5F));
    }

    private static void field(Canvas canvas, int x, int y, int width, int height, int edge) {
        canvas.round(x, y, width, height, RADIUS, Colors.RAISED);
        canvas.ring(x, y, width, height, RADIUS, edge);
    }

    private static Paint round(int color) {
        return (canvas, x, y, width, height) -> canvas.round(x, y, width, height, RADIUS, color);
    }

    private static Paint box(int color, boolean checked) {
        return (canvas, x, y, width, height) -> {
            canvas.round(x, y, width, height, RADIUS, color);
            if (checked) {
                int side = canvas.px(18);
                canvas.icon(Icon.CHECK, x + (width - side) / 2, y + (height - side) / 2, Colors.BACKGROUND);
            }
        };
    }

    private static void icon(String picture, Icon icon) {
        paint(picture, (canvas, x, y, width, height) -> {
            int side = canvas.px(18);
            canvas.icon(icon, x + (width - side) / 2, y + (height - side) / 2, ink);
        });
    }

    private static void paint(String picture, Paint paint) {
        PAINTS.put(game(picture), paint);
    }

    private static Identifier game(String path) {
        return Identifier.withDefaultNamespace(path);
    }
}
