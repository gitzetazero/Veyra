// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.lwjgl.sdl.SDLMessageBox;

/**
 * VEYRA is only played from its launcher. Each time, the launcher makes a new copy of the game that takes a single pass,
 * and tells that pass to the game that it starts. A copy taken from there does not start again.
 */
public final class Pass implements PreLaunchEntrypoint {
    private static final String FILE = "veyra.pass";

    /** Kept here because nothing of the game can be touched this early. */
    private static String launcher = "";

    @Override
    public void onPreLaunch() {
        ModContainer veyra =
                FabricLoader.getInstance().getModContainer(VeyraClient.ID).orElseThrow();
        // While VEYRA is being made it is a folder and there is no launcher.
        boolean making =
                veyra.getRootPaths().stream().allMatch(root -> root.getFileSystem() == FileSystems.getDefault());
        if (making) {
            return;
        }
        try {
            Path file = veyra.findPath(FILE).orElse(null);
            // The pass, and where the launcher waits for the client to talk with it.
            String[] told = told(System.in).split(" ", 2);
            if (file != null && opens(Files.readString(file), told[0])) {
                launcher = told.length > 1 ? told[1] : "";
                return;
            }
        } catch (IOException err) {
            throw new UncheckedIOException(err);
        }
        VeyraClient.LOG.error("VEYRA was not started by its launcher");
        boolean spanish = Locale.getDefault().getLanguage().equals("es");
        SDLMessageBox.SDL_ShowSimpleMessageBox(
                SDLMessageBox.SDL_MESSAGEBOX_INFORMATION,
                "VEYRA",
                spanish
                        ? "El cliente de VEYRA solo se abre desde Veyra Launcher."
                        : "The VEYRA client only opens from Veyra Launcher.",
                0);
        System.exit(1);
    }

    /** Where the launcher waits: its port and a secret. Nothing, if it does not. */
    static String launcher() {
        return launcher;
    }

    /** The first line, or nothing if nobody has written one: it never waits. */
    static String told(InputStream input) throws IOException {
        if (input.available() == 0) {
            return "";
        }
        String line = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8)).readLine();
        return line == null ? "" : line;
    }

    static boolean opens(String hash, String pass) {
        try {
            byte[] made = MessageDigest.getInstance("SHA-256").digest(pass.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(made).equals(hash);
        } catch (NoSuchAlgorithmException err) {
            throw new IllegalStateException(err);
        }
    }
}
