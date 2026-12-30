package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record PhoneChoicePayload(boolean chooseBobPhone) implements CustomPayload {
    public static final Id<PhoneChoicePayload> ID = new Id<>(Identifier.of(OutcastMod.MOD_ID, "phone_choice"));
    public static final PacketCodec<RegistryByteBuf, PhoneChoicePayload> CODEC = PacketCodec.ofStatic(
        (buf, value) -> buf.writeBoolean(value.chooseBobPhone()),
        buf -> new PhoneChoicePayload(buf.readBoolean())
    );
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
