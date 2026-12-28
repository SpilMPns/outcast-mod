package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client-to-server state for holding the Z curl key. */
public record CurlPayload(boolean curled) implements CustomPayload {
    public static final Id<CurlPayload> ID = new Id<>(Identifier.of(OutcastMod.MOD_ID, "curl"));
    public static final PacketCodec<RegistryByteBuf, CurlPayload> CODEC = PacketCodec.ofStatic(
        (buf, payload) -> buf.writeBoolean(payload.curled()),
        buf -> new CurlPayload(buf.readBoolean())
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
