package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerCurlSidewaysMixin {
    // Keep a matrix scope around the complete player render. The actual roll is
    // applied after vanilla's body-yaw transform by PlayerCurlWorldRollMixin.
    @Inject(method = "method_4215", at = @At("HEAD"), remap = false)
    private void outcast$beginSidewaysPose(AbstractClientPlayerEntity player, float yaw, float tickDelta,
                                           MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                           int light, CallbackInfo ci) {
        if (OutcastClient.isCurling(player)) {
            matrices.push();
        }
    }

    @Inject(method = "method_4215", at = @At("TAIL"), remap = false)
    private void outcast$endSidewaysPose(AbstractClientPlayerEntity player, float yaw, float tickDelta,
                                         MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                         int light, CallbackInfo ci) {
        if (OutcastClient.isCurling(player)) {
            matrices.pop();
        }
    }
}
