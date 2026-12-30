package com.spilmpns.outcast;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
/** Client request to start one of the existing OUTCAST scenes for testing. */
public record TestScenePayload(int scene) implements CustomPayload {
 public static final int SHAME=0, LESSON=1, ROOF=2;
 public static final Id<TestScenePayload> ID=new Id<>(Identifier.of(OutcastMod.MOD_ID,"test_scene"));
 public static final PacketCodec<RegistryByteBuf,TestScenePayload> CODEC=PacketCodec.ofStatic((buf,value)->buf.writeVarInt(value.scene()),buf->new TestScenePayload(buf.readVarInt()));
 @Override public Id<? extends CustomPayload> getId(){return ID;}
}
