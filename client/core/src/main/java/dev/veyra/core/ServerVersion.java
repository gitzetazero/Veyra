// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Finds out which version a server is. The number that a server answers is not enough: many repeat the one that they are
 * told, so that everybody can come in, while the game behind is much older.
 */
final class ServerVersion {
    /** Servers count how many times somebody calls, so these are few. */
    private static final int TRIES = 6;

    private static final int CONNECT = 3000;
    private static final int READ = 3000;
    private static final int LONGEST = 1 << 21;

    /** With so few digits, whatever a server says is read at once. */
    private static final Pattern NUMBER =
            Pattern.compile("(?<![\\d.])(\\d{1,3}+\\.\\d{1,3}+(?:\\.\\d{1,3}+)?+)(\\.[xX*])?+(?!\\d|\\.\\d)");

    private static final Pattern STYLE = Pattern.compile("§.");
    /** What is in front of many servers. Its version says nothing about the game behind. */
    private static final Pattern PROXY =
            Pattern.compile("(?i)bungee|waterfall|velocity|flamecord|travertine|gate|proxy");

    /**
     * A version of the game.
     *
     * @param number what it calls itself when it speaks to a server
     * @param names every version that speaks the same, such as 1.8 and 1.8.9
     */
    record Known(int number, List<String> names) {
        boolean is(String name, boolean any) {
            return names.contains(name) || any && names.stream().anyMatch(own -> own.startsWith(name + "."));
        }
    }

    /** What a server says when somebody that speaks `number` asks. Nothing if it does not answer. */
    interface Asker {
        @Nullable
        Answer ask(int number);
    }

    record Answer(int number, String name) {}

    /** Versions that are written in the name of a server, the newest first. */
    private record Written(List<Known> versions, boolean alone) {}

    private ServerVersion() {}

    /**
     * The number to go in with.
     *
     * @param known the versions that can be spoken, the newest first
     * @param own the version of this game
     */
    static int find(List<Known> known, int own, Asker server) {
        Answer answer = server.ask(own);
        if (answer == null) {
            answer = server.ask(own);
        }
        if (answer == null) {
            return own;
        }
        String name = STYLE.matcher(answer.name()).replaceAll("");
        Written written = read(known, name);
        if (answer.number() == own) {
            // It takes this version, but it may be an old game that somebody translates.
            if (written.alone() && !PROXY.matcher(name).find()) {
                int real = written.versions().getFirst().number();
                if (real != own && takes(server, real)) {
                    return real;
                }
            }
            return own;
        }
        int told = answer.number();
        if (known.stream().anyMatch(version -> version.number() == told)) {
            return told;
        }
        // The number is a joke or a sign to show something else in the list.
        List<Known> likely = new ArrayList<>(written.versions());
        String before = "";
        for (Known version : known) {
            String line = line(version.names().getFirst());
            if (!line.equals(before) && !likely.contains(version)) {
                likely.add(version);
            }
            before = line;
        }
        for (Known version : likely.subList(0, Math.min(TRIES, likely.size()))) {
            if (takes(server, version.number())) {
                return version.number();
            }
        }
        return written.versions().isEmpty()
                ? own
                : written.versions().getFirst().number();
    }

    /** A sentence that asks for another version, in the languages that most servers speak. */
    private static final Pattern ASKS = Pattern.compile(
            "(?iu)\\b(outdated|incompatible|unsupported|not supported|requires?|"
                    + "required|needs?|must|please use|you have to|only|necesit\\w*|requier\\w*|hace falta|debes|tienes que|usa|solo|sólo)\\b");

    /** The version that a server asks for in what it says, leaving out the ones that it has already refused. */
    static OptionalInt wanted(List<Known> known, String said, Set<Integer> refused) {
        String text = STYLE.matcher(said).replaceAll("");
        if (!ASKS.matcher(text).find()) {
            return OptionalInt.empty();
        }
        return read(known, text).versions().stream()
                .mapToInt(Known::number)
                .filter(number -> !refused.contains(number))
                .findFirst();
    }

    private static boolean takes(Asker server, int number) {
        Answer answer = server.ask(number);
        return answer != null && answer.number() == number;
    }

    /** 1.21 for 1.21.4. */
    private static String line(String name) {
        int second = name.indexOf('.', name.indexOf('.') + 1);
        return second < 0 ? name : name.substring(0, second);
    }

    private static Written read(List<Known> known, String name) {
        List<Known> found = new ArrayList<>();
        boolean range = false;
        Matcher matcher = NUMBER.matcher(name);
        while (matcher.find()) {
            String number = matcher.group(1);
            boolean any = matcher.group(2) != null;
            for (Known version : known) {
                if (version.is(number, any)) {
                    if (!found.contains(version)) {
                        found.add(version);
                    }
                    range |= beside(name, matcher.start(), -1) || beside(name, matcher.end() - 1, 1);
                    if (!any) {
                        break;
                    }
                }
            }
        }
        found.sort((one, other) -> Integer.compare(known.indexOf(one), known.indexOf(other)));
        return new Written(found, found.size() == 1 && !range);
    }

    /** Whether a version is only the end of several, as in "1.8+" or "1.8 - now". */
    private static boolean beside(String name, int from, int way) {
        int at = from + way;
        boolean space = false;
        while (at >= 0 && at < name.length() && name.charAt(at) == ' ') {
            at += way;
            space = true;
        }
        if (at < 0 || at >= name.length()) {
            return false;
        }
        char sign = name.charAt(at);
        // A line right before or after is part of a name, such as "Paper-1.8.8-R0.1".
        return "+–—<>≤≥~/|,&".indexOf(sign) >= 0 || sign == '-' && space;
    }

    /** Asks a server in the same way as the list of servers does. */
    static @Nullable Answer ask(InetSocketAddress address, String host, int port, int number) {
        try (Socket socket = new Socket()) {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(READ);
            socket.connect(address, CONNECT);
            ByteArrayOutputStream hello = new ByteArrayOutputStream();
            DataOutputStream to = new DataOutputStream(hello);
            write(to, 0);
            write(to, number);
            byte[] name = host.getBytes(StandardCharsets.UTF_8);
            write(to, name.length);
            to.write(name);
            to.writeShort(port);
            write(to, 1);
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(all);
            write(out, hello.size());
            hello.writeTo(out);
            // And right after it, the question.
            write(out, 1);
            write(out, 0);
            socket.getOutputStream().write(all.toByteArray());
            DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(socket.getInputStream()));
            read(in);
            if (read(in) != 0) {
                return null;
            }
            int length = read(in);
            if (length <= 0 || length > LONGEST) {
                return null;
            }
            byte[] text = new byte[length];
            in.readFully(text);
            return parse(new String(text, StandardCharsets.UTF_8));
        } catch (IOException silent) {
            return null;
        }
    }

    static @Nullable Answer parse(String text) {
        try {
            JsonElement all = JsonParser.parseString(text);
            if (!(all instanceof JsonObject status)
                    || !(status.get("version") instanceof JsonObject version)
                    || !version.has("protocol")) {
                return null;
            }
            JsonElement name = version.get("name");
            return new Answer(
                    version.get("protocol").getAsInt(),
                    name != null && name.isJsonPrimitive() ? name.getAsString() : "");
        } catch (JsonParseException
                | IllegalStateException
                | NumberFormatException
                | UnsupportedOperationException bad) {
            return null;
        }
    }

    private static int read(DataInputStream in) throws IOException {
        int all = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            byte part = in.readByte();
            all |= (part & 0x7F) << shift;
            if (part >= 0) {
                return all;
            }
        }
        throw new IOException("A number that is too long");
    }

    private static void write(DataOutputStream to, int value) throws IOException {
        int left = value;
        while ((left & ~0x7F) != 0) {
            to.writeByte(left & 0x7F | 0x80);
            left >>>= 7;
        }
        to.writeByte(left);
    }
}
