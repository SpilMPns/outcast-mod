package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerCurlSidewaysMixin {
    // In this project mappings are addressed by intermediary names because no refmap is loaded.
    // method_4215 is PlayerEntityRenderer.render in Minecraft 1.21.1 (Yarn build 3).
    @Inject(method = "method_4215", at = @At("HEAD"), remap = false)
    private void outcast$beginSidewaysPose(AbstractClientPlayerEntity player, float yaw, float tickDelta,
                                           MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                           int light, CallbackInfo ci) {
        if (!OutcastClient.isCurling()) return;

        matrices.push();
        // Rotate the complete player model as one unit around its center.
        matrices.translate(0.0D, 0.9D, 0.0D);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90.0F));
        matrices.translate(0.0D, -0.9D, 0.0D);
    }

    @Inject(method = "method_4215", at = @At("TAIL"), remap = false)
    private void outcast$endSidewaysPose(AbstractClientPlayerEntity player, float yaw, float tickDelta,
                                         MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                         int light, CallbackInfo ci) {
        if (!OutcastClient.isCurling()) return;
        matrices.pop();
    }
}
