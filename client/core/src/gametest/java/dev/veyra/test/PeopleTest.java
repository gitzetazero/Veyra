// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.veyra.core.link.Crew;
import dev.veyra.core.link.Link;
import dev.veyra.core.menu.Chime;
import dev.veyra.core.menu.Stage;
import dev.veyra.core.screen.People;
import dev.veyra.core.screen.Wardrobe;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;

/** The accounts, the skins and the language, with something that answers as the launcher does. */
final class PeopleTest {
    private static final String ALEX = "11111111111131118111111111111111";
    private static final String BOB = "22222222222232228222222222222222";

    private PeopleTest() {}

    /** The other side of the conversation. */
    private static final class Launcher implements AutoCloseable {
        private final ServerSocket door = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        private final Queue<JsonObject> heard = new ConcurrentLinkedQueue<>();
        private volatile Socket client;
        private volatile String active = ALEX;

        Launcher() throws IOException {
            Thread.ofPlatform().daemon().start(() -> {
                try (Socket socket = door.accept()) {
                    client = socket;
                    BufferedReader from =
                            new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    for (String line = from.readLine(); line != null; line = from.readLine()) {
                        hear(JsonParser.parseString(line).getAsJsonObject());
                    }
                } catch (IOException end) {
                    // The test is over.
                }
            });
        }

        private void hear(JsonObject said) throws IOException {
            heard.add(said);
            String type = said.get("type").getAsString();
            if (type.equals("hello")) {
                Clicks.check(said.get("secret").getAsString().equals("secret"), "it says the secret");
                accounts();
                return;
            }
            if (!said.has("number")) {
                return;
            }
            JsonObject answer = Link.of("answer");
            answer.add("number", said.get("number"));
            switch (type) {
                case "wardrobe" -> answer.add("wardrobe", wardrobe(false));
                case "wear" -> answer.add("wardrobe", wardrobe(true));
                case "findSkin" -> {
                    if (said.get("name").getAsString().equals("nobody_at_all")) {
                        answer.addProperty("problem", "noPlayer");
                    } else {
                        answer.add("look", look("", "Someone", Color.ORANGE));
                    }
                }
                default -> {}
            }
            say(answer);
            if (type.equals("selectAccount")) {
                active = said.get("id").getAsString();
                accounts();
                JsonObject enter = Link.of("enter");
                enter.addProperty("id", active);
                enter.addProperty("name", active.equals(ALEX) ? "Alex" : "Bob");
                enter.addProperty("token", "");
                say(enter);
            }
        }

        void say(JsonObject what) throws IOException {
            synchronized (this) {
                client.getOutputStream().write((what + "\n").getBytes(StandardCharsets.UTF_8));
            }
        }

        void accounts() throws IOException {
            JsonArray list = new JsonArray();
            list.add(account(ALEX, "Alex", null));
            list.add(account(BOB, "Bob", "data:image/png;base64," + picture(8, 8, Color.PINK)));
            JsonObject accounts = new JsonObject();
            accounts.add("list", list);
            accounts.addProperty("active", active);
            accounts.addProperty("canAddOffline", true);
            JsonObject said = Link.of("accounts");
            said.add("accounts", accounts);
            said.add("code", null);
            said.add("problem", null);
            say(said);
        }

        JsonObject last(String type) {
            JsonObject last = null;
            for (JsonObject one : heard) {
                if (one.get("type").getAsString().equals(type)) {
                    last = one;
                }
            }
            return last;
        }

        @Override
        public void close() throws IOException {
            client.close();
            door.close();
        }
    }

    private static JsonObject account(String id, String name, String face) {
        JsonObject account = new JsonObject();
        account.addProperty("id", id);
        account.addProperty("name", name);
        account.addProperty("kind", "offline");
        account.addProperty("face", face);
        return account;
    }

    private static JsonObject look(String id, String player, Color color) throws IOException {
        JsonObject look = new JsonObject();
        look.addProperty("id", id);
        look.addProperty("player", player);
        look.addProperty("front", "data:image/png;base64," + picture(16, 32, color));
        look.addProperty("image", picture(64, 64, color));
        look.addProperty("slim", false);
        return look;
    }

    private static JsonObject wardrobe(boolean worn) throws IOException {
        JsonObject all = new JsonObject();
        all.add("skin", look("", null, worn ? Color.MAGENTA : Color.CYAN));
        JsonArray capes = new JsonArray();
        for (String name : List.of("Migrator", "Vanilla")) {
            JsonObject cape = new JsonObject();
            cape.addProperty("id", name);
            cape.addProperty("name", name);
            cape.addProperty("picture", "data:image/png;base64," + picture(10, 16, Color.RED));
            cape.addProperty("image", picture(64, 32, Color.RED));
            cape.addProperty("worn", worn && name.equals("Migrator"));
            capes.add(cape);
        }
        all.add("capes", capes);
        JsonArray kept = new JsonArray();
        for (int i = 0; i < 9; i++) {
            kept.add(look("kept-" + i, null, Color.getHSBColor(i / 9F, 0.6F, 0.8F)));
        }
        all.add("kept", kept);
        return all;
    }

    /** Squares of a colour, to see where each part is. */
    private static String picture(int wide, int high, Color color) throws IOException {
        BufferedImage image = new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB);
        Graphics2D to = image.createGraphics();
        to.setColor(color);
        to.fillRect(0, 0, wide, high);
        to.setColor(color.darker());
        for (int i = 0; i < wide * high / 16; i++) {
            if ((i % (wide / 4) + i / (wide / 4)) % 2 == 0) {
                to.fillRect(i % (wide / 4) * 4, i / (wide / 4) * 4, 4, 4);
            }
        }
        to.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    static void run(ClientGameTestContext context) {
        try (Launcher launcher = new Launcher()) {
            context.runOnClient(client -> {
                client.gui.setScreen(new TitleScreen());
                Link.start(launcher.door.getLocalPort() + " secret");
            });
            context.waitFor(client -> Crew.all().size() == 2);
            accounts(context, launcher);
            wardrobe(context, launcher);
            language(context, launcher);
        } catch (IOException bad) {
            throw new AssertionError(bad);
        }
        context.waitFor(client -> !Link.open());
        context.runOnClient(client -> client.gui.setScreen(new People(new TitleScreen())));
        context.waitTicks(3);
        context.takeScreenshot("people-alone");
        context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));
        context.waitForScreen(TitleScreen.class);
    }

    private static void accounts(ClientGameTestContext context, Launcher launcher) throws IOException {
        // Whoever was coming has to be here before anybody else can come.
        context.waitFor(client -> Chime.played().contains("name") && !Stage.moves(), 300);
        context.waitTicks(2);
        context.takeScreenshot("people-title");
        Clicks.on(context, context.computeOnClient(client -> I18n.get("veyra.people")));
        context.waitForScreen(People.class);
        context.waitTicks(4);
        context.takeScreenshot("people");
        int before = Chime.played().size();
        Clicks.on(context, "Bob");
        context.waitFor(client -> client.getUser().getName().equals("Bob"));
        context.waitTicks(8);
        context.takeScreenshot("people-leaves");
        context.waitFor(client -> Chime.played().size() == before + 2, 200);
        context.waitFor(client -> !Stage.moves(), 200);
        context.waitTicks(2);
        context.takeScreenshot("people-comes");
        List<String> played = context.computeOnClient(client -> Chime.played());
        Clicks.check(List.of("leap", "fade").contains(played.get(before)), "one leaves with its sound: " + played);
        Clicks.check(!played.get(before + 1).equals("name"), "and the other comes with its own: " + played);
        Clicks.check(
                played.stream().filter("name"::equals).count() == 1, "the name is only heard at the start: " + played);
        Clicks.check(
                context.computeOnClient(client -> client.getGameProfile().name().equals("Bob")
                        && client.getPlayerSocialManager() != null
                        && client.getProfileKeyPairManager() != null),
                "the game has everything of the new account");
        JsonObject code = Link.of("accounts");
        code.add("accounts", JsonParser.parseString("{\"list\":[],\"active\":null,\"canAddOffline\":false}"));
        code.addProperty("code", "ABCD1234");
        launcher.say(code);
        context.waitFor(client -> Crew.code().equals("ABCD1234"));
        context.waitTicks(3);
        context.takeScreenshot("people-code");
        launcher.accounts();
        context.waitFor(client -> Crew.code().isEmpty());
    }

    private static void wardrobe(ClientGameTestContext context, Launcher launcher) {
        Clicks.on(context, context.computeOnClient(client -> I18n.get("veyra.wardrobe")));
        context.waitForScreen(Wardrobe.class);
        context.waitTicks(15);
        context.takeScreenshot("wardrobe");
        context.getInput().typeChars("nobody_at_all");
        context.waitFor(client -> launcher.last("findSkin") != null);
        context.waitTicks(4);
        context.takeScreenshot("wardrobe-nobody");
        context.runOnClient(client -> client.gui.setScreen(new Wardrobe(new TitleScreen())));
        context.waitTicks(5);
        context.getInput().typeChars("Someone");
        context.waitFor(
                client -> launcher.last("findSkin").get("name").getAsString().equals("Someone"));
        context.waitTicks(10);
        context.takeScreenshot("wardrobe-found");
        Clicks.on(context, context.computeOnClient(client -> I18n.get("veyra.wardrobe.wear")));
        context.waitFor(client -> launcher.last("wear") != null);
        JsonObject change = launcher.last("wear").getAsJsonObject("change");
        Clicks.check(
                change.get("type").getAsString().equals("player")
                        && change.get("name").getAsString().equals("Someone"),
                "it asks for the skin of the one that was found: " + change);
        context.waitTicks(5);
        context.takeScreenshot("wardrobe-worn");
        Clicks.on(context, "Migrator");
        context.waitTicks(20);
        context.takeScreenshot("wardrobe-cape");
        Clicks.on(context, context.computeOnClient(client -> I18n.get("veyra.wardrobe.none")));
        context.waitTicks(3);
        Clicks.check(launcher.last("wear").getAsJsonObject("change").get("id").isJsonNull(), "no cape is a cape too");
        context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));
        context.waitTicks(20);
        context.takeScreenshot("wardrobe-title");
    }

    private static void language(ClientGameTestContext context, Launcher launcher) throws IOException {
        String before = context.computeOnClient(client -> client.options.languageCode);
        String other = before.equals("en_us") ? "es_es" : "en_us";
        JsonObject said = Link.of("language");
        said.addProperty("code", other);
        launcher.say(said);
        context.waitFor(client -> client.getLanguageManager().getSelected().equals(other));
        Clicks.check(context.computeOnClient(client -> client.gui.overlay() == null), "nothing is loaded again");
        Clicks.check(launcher.last("language") == null, "what the launcher says is not told back to it");
        context.runOnClient(client -> dev.veyra.core.Tongue.choose(before));
        context.waitFor(client -> launcher.last("language") != null);
        Clicks.check(launcher.last("language").get("code").getAsString().equals(before), "the launcher follows");
    }
}
