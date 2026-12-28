package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.UUID;

/** Requests a one-frame client-side photo from an observing mob's camera. */
public record PhonePhotoPayload(UUID observerId) implements CustomPayload {
    public static final Id<PhonePhotoPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "phone_photo"));
    public static final PacketCodec<RegistryByteBuf, PhonePhotoPayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> buf.writeUuid(payload.observerId()),
            buf -> new PhonePhotoPayload(buf.readUuid())
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
