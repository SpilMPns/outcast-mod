package com.spilmpns.outcast;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-to-client notification for harassment state and forced curl transitions. */
public record HarassmentStatePayload(boolean active, boolean forceUncurl, boolean forceCurl) implements CustomPayload {
    public HarassmentStatePayload(boolean active) {
        this(active, false, false);
    }

    public HarassmentStatePayload(boolean active, boolean forceUncurl) {
        this(active, forceUncurl, false);
    }

    public static final Id<HarassmentStatePayload> ID =
        new Id<>(Identifier.of(OutcastMod.MOD_ID, "harassment_state"));
    public static final PacketCodec<RegistryByteBuf, HarassmentStatePayload> CODEC =
        PacketCodec.ofStatic(
            (buf, payload) -> {
                buf.writeBoolean(payload.active());
                buf.writeBoolean(payload.forceUncurl());
                buf.writeBoolean(payload.forceCurl());
            },
            buf -> new HarassmentStatePayload(buf.readBoolean(), buf.readBoolean(), buf.readBoolean())
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
