package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** A single social-feed post authored by a mob. */
public record PhoneNewsPayload(String author, String message) implements CustomPayload {
    public static final Id<PhoneNewsPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "phone_news"));
    public static final PacketCodec<RegistryByteBuf, PhoneNewsPayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> {
                buf.writeString(payload.author(), 64);
                buf.writeString(payload.message(), 512);
            },
            buf -> new PhoneNewsPayload(buf.readString(64), buf.readString(512))
        );

    public PhoneNewsPayload(String message) {
        this("Житель", message);
    }

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
