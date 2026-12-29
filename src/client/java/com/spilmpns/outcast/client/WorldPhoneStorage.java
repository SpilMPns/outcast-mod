package com.spilmpns.outcast.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.WorldSavePath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Gives each singleplayer save (or remote server/dimension) its own phone data folder. */
public final class WorldPhoneStorage {
    private WorldPhoneStorage() {}

    public static Path directoryFor(MinecraftClient client) {
        String identity;
        if (client.getServer() != null) {
            identity = "singleplayer|" + client.getServer()
                .getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
        } else {
            var server = client.getCurrentServerEntry();
            String address = server == null ? "unknown-server" : server.address;
            String dimension = client.world == null ? "unknown-dimension"
                : client.world.getRegistryKey().getValue().toString();
            identity = "multiplayer|" + address + "|" + dimension;
        }

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(identity.getBytes(StandardCharsets.UTF_8));
            return FabricLoader.getInstance().getConfigDir()
                .resolve("outcast-worlds").resolve(HexFormat.of().formatHex(digest));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create world-specific phone storage key", exception);
        }
    }
}
