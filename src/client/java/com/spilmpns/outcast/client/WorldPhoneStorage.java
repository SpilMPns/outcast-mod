package com.spilmpns.outcast.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.WorldSavePath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Keeps each player's phone data separate for every singleplayer save or remote server. */
public final class WorldPhoneStorage {
    private WorldPhoneStorage() {}

    public static Path directoryFor(MinecraftClient client) {
        if (client.player == null) {
            throw new IllegalStateException("Player data is unavailable before joining a world");
        }

        final String identity;
        if (client.isInSingleplayer()) {
            // Never let a singleplayer save fall through to the shared "unknown-server"
            // bucket. That fallback made separate local worlds reuse one phone gallery
            // whenever the integrated-server reference was not ready yet.
            var integratedServer = client.getServer();
            if (integratedServer == null) {
                throw new IllegalStateException("Integrated server is not ready; defer phone storage initialization");
            }
            Path saveRoot = integratedServer.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
            String levelName = integratedServer.getSaveProperties().getLevelName();
            identity = "singleplayer|" + saveRoot + "|level|" + levelName
                + "|player|" + client.player.getUuid();
        } else {
            var server = client.getCurrentServerEntry();
            String address = server == null ? "unknown-server" : server.address.trim().toLowerCase(java.util.Locale.ROOT);
            identity = "multiplayer|" + address + "|player|" + client.player.getUuid();
        }

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(identity.getBytes(StandardCharsets.UTF_8));
            return FabricLoader.getInstance().getConfigDir()
                .resolve("outcast-worlds").resolve(HexFormat.of().formatHex(digest));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create player-specific phone storage key", exception);
        }
    }
}