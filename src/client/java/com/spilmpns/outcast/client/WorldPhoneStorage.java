package com.spilmpns.outcast.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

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

        String identity;
        if (client.getServer() != null) {
            identity = "singleplayer|" + client.getServer()
                .getSavePath(net.minecraft.util.WorldSavePath.ROOT).toAbsolutePath().normalize();
        } else {
            var server = client.getCurrentServerEntry();
            String address = server == null ? "unknown-server" : server.address;
            identity = "multiplayer|" + address;
        }
        // The UUID prevents two accounts on the same server from sharing a local feed or gallery.
        identity += "|player|" + client.player.getUuid();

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