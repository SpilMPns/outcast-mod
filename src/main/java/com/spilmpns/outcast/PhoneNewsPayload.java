package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-to-client news item for the OUTCAST phone feed. */
public record PhoneNewsPayload(String message) implements CustomPayload {
    public static final Id<PhoneNewsPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "phone_news"));
    public static final PacketCodec<RegistryByteBuf, PhoneNewsPayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> buf.writeString(payload.message(), 512),
            buf -> new PhoneNewsPayload(buf.readString(512))
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
