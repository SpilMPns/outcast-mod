package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Requests a one-frame client-side photo from an observing mob's camera. */
public record PhonePhotoPayload(int observerEntityId) implements CustomPayload {
    public static final Id<PhonePhotoPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "phone_photo"));
    public static final PacketCodec<RegistryByteBuf, PhonePhotoPayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> buf.writeVarInt(payload.observerEntityId()),
            buf -> new PhonePhotoPayload(buf.readVarInt())
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
