package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client-side render role for the mob currently acting in the harassment scene. */
public record MobAnimationPayload(int entityId, int pose) implements CustomPayload {
    public static final Id<MobAnimationPayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "mob_animation"));
    public static final PacketCodec<RegistryByteBuf, MobAnimationPayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> {
                buf.writeVarInt(payload.entityId());
                buf.writeVarInt(payload.pose());
            },
            buf -> new MobAnimationPayload(buf.readVarInt(), buf.readVarInt())
        );

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
