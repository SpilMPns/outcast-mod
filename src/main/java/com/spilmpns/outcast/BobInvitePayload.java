package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record BobInvitePayload(boolean active, boolean choicePhase, String message) implements CustomPayload {
    public static final Id<BobInvitePayload> ID = new Id<>(Identifier.of(OutcastMod.MOD_ID, "bob_invite"));
    public static final PacketCodec<RegistryByteBuf, BobInvitePayload> CODEC = PacketCodec.ofStatic(
        (buf, value) -> {
            buf.writeBoolean(value.active());
            buf.writeBoolean(value.choicePhase());
            buf.writeString(value.message(), 512);
        },
        buf -> new BobInvitePayload(buf.readBoolean(), buf.readBoolean(), buf.readString(512))
    );
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
