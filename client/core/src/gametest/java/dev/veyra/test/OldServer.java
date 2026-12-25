// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

/** The least that a 1.8 server can be: a stone floor with a zombie on it. It counts the hits that arrive. */
final class OldServer implements AutoCloseable {
    static final int ZOMBIE = 77;
    private static final int PROTOCOL = 47;

    private static String status(String name, int number) {
        return "{\"version\":{\"name\":\"" + name + "\",\"protocol\":" + number + "},"
                + "\"players\":{\"max\":1,\"online\":0},\"description\":{\"text\":\"1.8.8\"}}";
    }

    /** Whether something in front of it says that everybody can come in, as Velocity does. */
    private final boolean proxy;

    final AtomicInteger hits = new AtomicInteger();
    final AtomicInteger refusals = new AtomicInteger();
    final AtomicInteger blocks = new AtomicInteger();
    /** The version that the last player who came in said it had. */
    volatile int spoken;

    volatile Throwable wrong;

    private final ServerSocket socket = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());

    OldServer(boolean proxy) throws IOException {
        this.proxy = proxy;
        Thread.ofVirtual().start(() -> {
            while (!socket.isClosed()) {
                try {
                    Socket player = socket.accept();
                    Thread.ofVirtual().start(() -> attend(player));
                } catch (IOException closed) {
                    return;
                }
            }
        });
    }

    String address() {
        return "127.0.0.1:" + socket.getLocalPort();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    private interface Body {
        void write(DataOutputStream to) throws IOException;
    }

    private void attend(Socket player) {
        try (player) {
            DataInputStream in = new DataInputStream(player.getInputStream());
            DataOutputStream out = new DataOutputStream(player.getOutputStream());
            DataInputStream hello = packet(in);
            number(hello);
            int version = number(hello);
            text(hello);
            hello.readUnsignedShort();
            if (number(hello) == 1) {
                packet(in);
                send(
                        out,
                        0x00,
                        to -> text(to, proxy ? status("Velocity 1.7.2-26.4.1", version) : status("1.8.8", PROTOCOL)));
                DataInputStream ping = packet(in);
                number(ping);
                long time = ping.readLong();
                send(out, 0x01, to -> to.writeLong(time));
                return;
            }
            spoken = version;
            DataInputStream login = packet(in);
            if (version != PROTOCOL) {
                if (proxy) {
                    refusals.incrementAndGet();
                    send(out, 0x00, to -> text(to, "{\"text\":\"Outdated client! Please use 1.8.8\"}"));
                }
                return;
            }
            number(login);
            String name = text(login);
            send(out, 0x02, to -> {
                text(to, "11111111-2222-3333-8444-555555555555");
                text(to, name);
            });
            world(out);
            if (proxy) {
                // A place inside it wants another version.
                send(out, 0x02, to -> {
                    text(to, "{\"text\":\"Necesitas la 1.12.2 para entrar en Survival\"}");
                    to.writeByte(0);
                });
            }
            while (true) {
                DataInputStream said = packet(in);
                switch (number(said)) {
                    case 0x02 -> {
                        if (number(said) == ZOMBIE && number(said) == 1) {
                            hits.incrementAndGet();
                        }
                    }
                    case 0x08 -> blocks.incrementAndGet();
                    default -> {}
                }
            }
        } catch (java.io.EOFException | java.net.SocketException gone) {
            // The player left, or only wanted to know the version.
        } catch (IOException | RuntimeException bad) {
            wrong = bad;
        }
    }

    private static void world(DataOutputStream out) throws IOException {
        send(out, 0x01, to -> {
            to.writeInt(1);
            to.writeByte(0);
            to.writeByte(0);
            to.writeByte(1);
            to.writeByte(1);
            text(to, "flat");
            to.writeBoolean(false);
        });
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                chunk(out, x, z);
            }
        }
        send(out, 0x08, to -> {
            to.writeDouble(0.5);
            to.writeDouble(4);
            to.writeDouble(0.5);
            to.writeFloat(0);
            to.writeFloat(15);
            to.writeByte(0);
        });
        // A sword, in the first place of the bar.
        send(out, 0x2F, to -> {
            to.writeByte(0);
            to.writeShort(36);
            to.writeShort(276);
            to.writeByte(1);
            to.writeShort(0);
            to.writeByte(0);
        });
        send(out, 0x0F, to -> {
            number(to, ZOMBIE);
            to.writeByte(54);
            to.writeInt(16);
            to.writeInt(4 * 32);
            to.writeInt(80);
            to.writeByte(127);
            to.writeByte(0);
            to.writeByte(127);
            to.writeShort(0);
            to.writeShort(0);
            to.writeShort(0);
            to.writeByte(0x7F);
        });
    }

    private static void chunk(DataOutputStream out, int x, int z) throws IOException {
        byte[] data = new byte[8192 + 2048 + 2048 + 256];
        for (int i = 0; i < 4 * 256; i++) {
            data[2 * i] = 1 << 4;
        }
        java.util.Arrays.fill(data, 8192, 8192 + 4096, (byte) 0xFF);
        java.util.Arrays.fill(data, 8192 + 4096, data.length, (byte) 1);
        send(out, 0x21, to -> {
            to.writeInt(x);
            to.writeInt(z);
            to.writeBoolean(true);
            to.writeShort(1);
            number(to, data.length);
            to.write(data);
        });
    }

    private static void send(DataOutputStream out, int kind, Body body) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream to = new DataOutputStream(bytes);
        number(to, kind);
        body.write(to);
        number(out, bytes.size());
        bytes.writeTo(out);
        out.flush();
    }

    private static DataInputStream packet(DataInputStream in) throws IOException {
        byte[] bytes = new byte[number(in)];
        in.readFully(bytes);
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }

    private static int number(DataInputStream in) throws IOException {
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

    private static void number(DataOutputStream to, int value) throws IOException {
        int left = value;
        while ((left & ~0x7F) != 0) {
            to.writeByte(left & 0x7F | 0x80);
            left >>>= 7;
        }
        to.writeByte(left);
    }

    private static String text(DataInputStream in) throws IOException {
        byte[] bytes = new byte[number(in)];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void text(DataOutputStream to, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        number(to, bytes.length);
        to.write(bytes);
    }
}
