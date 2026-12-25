// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.link;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.veyra.core.Tongue;
import dev.veyra.core.VeyraClient;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * The conversation with the launcher, which is who knows the accounts, the skins and the language. It never leaves this
 * computer. Each message is a line of JSON, and `link.rs` in the launcher is the other half.
 *
 * <p>Everything here is used from the game's own thread, except for what waits for the launcher to say something.
 */
public final class Link {
    /** What is told instead of an answer when the launcher is not there. */
    public static final String CLOSED = "closed";

    private static final Map<Integer, Consumer<JsonObject>> WAITING = new HashMap<>();
    private static @Nullable Writer launcher;
    private static int last;

    private Link() {}

    /** @param where the port where the launcher waits, and a secret. Nothing, if it does not */
    public static void start(String where) {
        if (!where.contains(" ")) {
            return;
        }
        String[] parts = where.split(" ");
        Thread.ofPlatform().daemon().name("Veyra Launcher").start(() -> listen(Integer.parseInt(parts[0]), parts[1]));
    }

    public static boolean open() {
        return launcher != null;
    }

    private static void listen(int port, String secret) {
        Minecraft client = Minecraft.getInstance();
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.setTcpNoDelay(true);
            Writer to = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            JsonObject hello = of("hello");
            hello.addProperty("secret", secret);
            to.write(hello + "\n");
            to.flush();
            client.execute(() -> launcher = to);
            BufferedReader from =
                    new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            for (String line = from.readLine(); line != null; line = from.readLine()) {
                JsonObject said = JsonParser.parseString(line).getAsJsonObject();
                client.execute(() -> hear(said));
            }
        } catch (IOException | JsonParseException | IllegalStateException err) {
            // What was said may have a secret, so only the kind of problem is shown.
            VeyraClient.LOG.warn(
                    "The launcher is no longer there: {}", err.getClass().getSimpleName());
        }
        client.execute(Link::closed);
    }

    private static void closed() {
        launcher = null;
        JsonObject answer = new JsonObject();
        answer.addProperty("problem", CLOSED);
        Map<Integer, Consumer<JsonObject>> left = Map.copyOf(WAITING);
        WAITING.clear();
        left.values().forEach(then -> then.accept(answer));
    }

    private static void hear(JsonObject said) {
        switch (said.get("type").getAsString()) {
            case "language" -> Tongue.follow(said.get("code").getAsString());
            case "accounts" -> Crew.follow(said);
            case "enter" -> Crew.enter(text(said, "id"), text(said, "name"), text(said, "token"));
            case "answer" -> {
                Consumer<JsonObject> then = WAITING.remove(said.get("number").getAsInt());
                if (then != null) {
                    then.accept(said);
                }
            }
            default -> {}
        }
    }

    /** A text of a message, or an empty one if it has none. */
    static String text(JsonObject from, String name) {
        return from.has(name) && !from.get(name).isJsonNull() ? from.get(name).getAsString() : "";
    }

    public static JsonObject of(String type) {
        JsonObject message = new JsonObject();
        message.addProperty("type", type);
        return message;
    }

    public static void say(JsonObject message) {
        if (launcher == null) {
            return;
        }
        try {
            launcher.write(message + "\n");
            launcher.flush();
        } catch (IOException err) {
            closed();
        }
    }

    /** Says something that has an answer. It has a `problem`, as the launcher calls it, if it could not be done. */
    public static void ask(JsonObject message, Consumer<JsonObject> then) {
        if (launcher == null) {
            JsonObject answer = new JsonObject();
            answer.addProperty("problem", CLOSED);
            then.accept(answer);
            return;
        }
        message.addProperty("number", ++last);
        WAITING.put(last, then);
        say(message);
    }
}
