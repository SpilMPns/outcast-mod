package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record ShameEventPayload(boolean active, String title, int durationTicks) implements CustomPayload {
    public static final Id<ShameEventPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "shame_event"));
    public static final PacketCodec<RegistryByteBuf, ShameEventPayload> CODEC = PacketCodec.ofStatic(
        (buf, value) -> {
            buf.writeBoolean(value.active());
            buf.writeString(value.title(), 256);
            buf.writeVarInt(value.durationTicks());
        },
        buf -> new ShameEventPayload(buf.readBoolean(), buf.readString(256), buf.readVarInt())
    );
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
