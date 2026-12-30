package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.UUID;

/** A social-feed post addressed to one specific player. */
public record PhoneNewsPayload(UUID playerId, String author, String message) implements CustomPayload {
    public static final Id<PhoneNewsPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "phone_news"));
    public static final PacketCodec<RegistryByteBuf, PhoneNewsPayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> {
                buf.writeUuid(payload.playerId());
                buf.writeString(payload.author(), 64);
                buf.writeString(payload.message(), 512);
            },
            buf -> new PhoneNewsPayload(buf.readUuid(), buf.readString(64), buf.readString(512))
        );

    public PhoneNewsPayload(UUID playerId, String message) {
        this(playerId, "Житель", message);
    }

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}