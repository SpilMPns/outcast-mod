package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-to-client notification that a staged harassment scene is active. */
public record HarassmentStatePayload(boolean active) implements CustomPayload {
    public static final Id<HarassmentStatePayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "harassment_state"));
    public static final PacketCodec<RegistryByteBuf, HarassmentStatePayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> buf.writeBoolean(payload.active()),
            buf -> new HarassmentStatePayload(buf.readBoolean())
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
