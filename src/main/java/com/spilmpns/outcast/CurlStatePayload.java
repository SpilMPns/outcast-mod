package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.UUID;

/** Server-authoritative curl pose for rendering every player on every client. */
public record CurlStatePayload(UUID playerId, boolean curled) implements CustomPayload {
    public static final Id<CurlStatePayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "curl_state"));
    public static final PacketCodec<RegistryByteBuf, CurlStatePayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> {
                buf.writeUuid(payload.playerId());
                buf.writeBoolean(payload.curled());
            },
            buf -> new CurlStatePayload(buf.readUuid(), buf.readBoolean())
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
