// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.link.Crew;
import dev.veyra.core.link.Link;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.screen.ModulesScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** VEYRA client entrypoint. */
public final class VeyraClient implements ClientModInitializer {
    public static final String ID = "veyra";
    public static final Logger LOG = LoggerFactory.getLogger("VEYRA");

    private static final KeyMapping.Category KEYS = KeyMapping.Category.register(id("keys"));
    /** Opens and closes the modules. */
    public static final KeyMapping OPEN = new KeyMapping("key.veyra.modules", InputConstants.KEY_RSHIFT, KEYS);

    public static final KeyMapping ZOOM = new KeyMapping("key.veyra.zoom", InputConstants.KEY_C, KEYS);

    /** While it is held, the dances are around the player. */
    public static final KeyMapping EMOTES = new KeyMapping("key.veyra.emotes", InputConstants.KEY_B, KEYS);

    /** Remembers the place where the player is, or forgets it. */
    public static final KeyMapping WAYPOINT = new KeyMapping("key.veyra.waypoint", InputConstants.KEY_N, KEYS);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitializeClient() {
        KeyMappingHelper.registerKeyMapping(OPEN);
        KeyMappingHelper.registerKeyMapping(ZOOM);
        KeyMappingHelper.registerKeyMapping(EMOTES);
        KeyMappingHelper.registerKeyMapping(WAYPOINT);
        Modules.start(FabricLoader.getInstance().getConfigDir().resolve("veyra.json"));
        ClientTickEvents.END_CLIENT_TICK.register(VeyraClient::tick);
        if (OldServers.here()) {
            ClientLifecycleEvents.CLIENT_STARTED.register(client -> OldServers.start());
        }
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> Link.start(Pass.launcher()));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> Modules.save());
        String version = FabricLoader.getInstance()
                .getModContainer(ID)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
                .orElse("?");
        LOG.info("VEYRA core initialized {}", version);
    }

    private static void tick(Minecraft client) {
        Crew.tick(client);
        while (OPEN.consumeClick()) {
            if (client.player != null && client.gui.screen() == null) {
                client.gui.setScreen(new ModulesScreen(null));
            }
        }
        Modules.tick(client);
    }
}
