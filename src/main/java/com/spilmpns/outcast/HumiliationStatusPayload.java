package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.UUID;

/** Server-to-client status for the three-stage humiliation effect. */
public record HumiliationStatusPayload(UUID playerId, boolean active, int stage, int durationTicks) implements CustomPayload {
    public static final Id<HumiliationStatusPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "humiliation_status"));
    public static final PacketCodec<RegistryByteBuf, HumiliationStatusPayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> {
                buf.writeUuid(payload.playerId());
                buf.writeBoolean(payload.active());
                buf.writeVarInt(payload.stage());
                buf.writeVarInt(payload.durationTicks());
            },
            buf -> new HumiliationStatusPayload(buf.readUuid(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt())
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
