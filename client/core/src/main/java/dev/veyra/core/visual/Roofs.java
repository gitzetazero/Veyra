// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * How high the last thing under the open sky is, around the player, where the graphics card can read it. A few pieces of
 * the world are looked at in each tick, those that are near more often.
 */
final class Roofs {
    /** In pieces of the world, of 16 blocks each. What comes in from one side takes the place of what is left behind. */
    private static final int SIDE = 16;

    private static final int EACH = 4;
    private static final int COPY_TO_AND_READ = 5;
    private static final int LOWEST = 1024;

    private final ByteBuffer heights = ByteBuffer.allocateDirect(16 * 16 * 4);
    private @Nullable GpuTexture texture;
    private @Nullable GpuTextureView view;
    private @Nullable ClientLevel level;
    private int next;

    void tick(ClientLevel now, LocalPlayer player) {
        int x = player.chunkPosition().x();
        int z = player.chunkPosition().z();
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        if (texture == null) {
            texture = RenderSystem.getDevice()
                    .createTexture(
                            () -> "VEYRA heights", COPY_TO_AND_READ, GpuFormat.RGBA8_UNORM, SIDE * 16, SIDE * 16, 1, 1);
            view = RenderSystem.getDevice().createTextureView(texture);
        }
        if (level != now) {
            level = now;
            for (int i = 0; i < SIDE * SIDE; i++) {
                look(encoder, now, x + i % SIDE - SIDE / 2, z + i / SIDE - SIDE / 2);
            }
            return;
        }
        look(encoder, now, x + next % 3 - 1, z + next / 3 % 3 - 1);
        for (int i = 0; i < EACH; i++) {
            next = (next + 1) % (SIDE * SIDE * 9);
            look(encoder, now, x + next % SIDE - SIDE / 2, z + next / SIDE % SIDE - SIDE / 2);
        }
    }

    private void look(CommandEncoder encoder, ClientLevel now, int x, int z) {
        LevelChunk chunk = now.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
        heights.clear();
        for (int i = 0; i < 256; i++) {
            int height = chunk == null
                    ? now.getMinY()
                    : chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, i & 15, i >> 4) + 1;
            heights.put((byte) (height + LOWEST >> 8))
                    .put((byte) (height + LOWEST))
                    .putShort((short) 0);
        }
        heights.flip();
        encoder.writeToTexture(
                texture, heights, 0, 0, Math.floorMod(x, SIDE) * 16, Math.floorMod(z, SIDE) * 16, 16, 16);
    }

    @Nullable
    GpuTextureView view() {
        return view;
    }
}
