// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import dev.veyra.core.VeyraClient;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;

/** An image of the player's own. A copy of it is kept with the settings, so that the first one can be moved. */
public final class Picture extends Option {
    /** The most that is taken, in bytes. */
    private static final long MOST = 16 << 20;

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G'};

    private final String name;
    private int version;

    /** @param name of the copy, without its ending */
    public Picture(String id, String name) {
        super(id);
        this.name = name;
    }

    public Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("veyra").resolve(name + ".png");
    }

    public boolean has() {
        return Files.isRegularFile(file());
    }

    /** It changes when the image does. */
    public int version() {
        return version;
    }

    /** Whether it was a PNG that could be taken. */
    public boolean take(Path from) {
        try {
            if (!Files.isRegularFile(from) || Files.size(from) > MOST) {
                return false;
            }
            byte[] all = Files.readAllBytes(from);
            for (int i = 0; i < PNG.length; i++) {
                if (all.length < PNG.length || all[i] != PNG[i]) {
                    return false;
                }
            }
            Files.createDirectories(file().getParent());
            Path next = file().resolveSibling(name + ".new");
            Files.write(next, all);
            Files.move(next, file(), StandardCopyOption.REPLACE_EXISTING);
            version++;
            return true;
        } catch (IOException err) {
            VeyraClient.LOG.warn("The image could not be taken", err);
            return false;
        }
    }

    /** Forgets it. The one that it was copied from stays where it is. */
    @Override
    public void reset() {
        try {
            Files.deleteIfExists(file());
            version++;
        } catch (IOException err) {
            VeyraClient.LOG.warn("The image could not be taken away", err);
        }
    }

    @Override
    public JsonElement save() {
        return JsonNull.INSTANCE;
    }

    @Override
    public void load(JsonElement saved) {}
}
