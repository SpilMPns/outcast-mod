package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-to-client toggle for the recording ambience during one-sided harassment. */
public record RecordingStatePayload(boolean active) implements CustomPayload {
    public static final Id<RecordingStatePayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "recording_state"));
    public static final PacketCodec<RegistryByteBuf, RecordingStatePayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> buf.writeBoolean(payload.active()),
            buf -> new RecordingStatePayload(buf.readBoolean())
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
