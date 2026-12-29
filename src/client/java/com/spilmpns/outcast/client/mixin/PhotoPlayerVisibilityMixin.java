package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.PhonePhotoCapture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * During a mob POV capture, the camera remains in first person at the observer,
 * but the local player's renderer temporarily behaves as third person so the
 * player model and skin are not suppressed by vanilla's first-person check.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class PhotoPlayerVisibilityMixin {
    @Unique
    private Perspective outcast$previousPerspective;

    @Inject(method = "render", at = @At("HEAD"))
    private void outcast$showLocalPlayerDuringPhoto(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (PhonePhotoCapture.isCaptureInProgress() && client.player != null && entity == client.player) {
            outcast$previousPerspective = client.options.getPerspective();
            client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void outcast$restorePerspectiveAfterPlayerRender(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        if (outcast$previousPerspective == null) return;
        MinecraftClient.getInstance().options.setPerspective(outcast$previousPerspective);
        outcast$previousPerspective = null;
    }
}
