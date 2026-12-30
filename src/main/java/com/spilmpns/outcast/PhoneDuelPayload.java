package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-authoritative progress of the rooftop phone duel. */
public record PhoneDuelPayload(boolean active, boolean draw, int iphoneHealth,
                               int samsungHealth, String message) implements CustomPayload {
    public static final Id<PhoneDuelPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "phone_duel"));
    public static final PacketCodec<RegistryByteBuf, PhoneDuelPayload> CODEC =
        PacketCodec.ofStatic((buf, value) -> {
            buf.writeBoolean(value.active());
            buf.writeBoolean(value.draw());
            buf.writeVarInt(value.iphoneHealth());
            buf.writeVarInt(value.samsungHealth());
            buf.writeString(value.message(), 256);
        }, buf -> new PhoneDuelPayload(buf.readBoolean(), buf.readBoolean(),
            buf.readVarInt(), buf.readVarInt(), buf.readString(256)));

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
