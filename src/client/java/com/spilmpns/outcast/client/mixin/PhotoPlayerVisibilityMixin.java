package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.PhonePhotoCapture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * During a mob POV capture, keep the camera at the observer while temporarily
 * allowing the local player's model to render despite the first-person camera.
 */
@Mixin(targets = "net.minecraft.class_922")
public abstract class PhotoPlayerVisibilityMixin {
    @Unique
    private Perspective outcast$previousPerspective;

    @Inject(method = "method_4054", at = @At("HEAD"), remap = false)
    private void outcast$showLocalPlayerDuringPhoto(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (PhonePhotoCapture.isCaptureInProgress() && client.player != null && entity == client.player) {
            outcast$previousPerspective = client.options.getPerspective();
            client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
    }

    @Inject(method = "method_4054", at = @At("RETURN"), remap = false)
    private void outcast$restorePerspectiveAfterPlayerRender(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        if (outcast$previousPerspective == null) return;
        MinecraftClient.getInstance().options.setPerspective(outcast$previousPerspective);
        outcast$previousPerspective = null;
    }
}
