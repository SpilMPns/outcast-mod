package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.PhonePhotoCapture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The dispatcher can skip rendering the local player before the player renderer
 * is entered. Temporarily switch perspective at the dispatcher boundary so the
 * complete player model is included in observer POV screenshots.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class PhotoPlayerVisibilityMixin {
    @Unique
    private Perspective outcast$previousPerspective;

    @Inject(method = "method_3954", at = @At("HEAD"), remap = false)
    private void outcast$allowLocalPlayerRender(Entity entity, double x, double y, double z,
            float yaw, float tickDelta, MatrixStack matrices,
            VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (PhonePhotoCapture.isCaptureInProgress() && client.player != null
                && client.getCameraEntity() != client.player && entity == client.player) {
            outcast$previousPerspective = client.options.getPerspective();
            client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
    }

    @Inject(method = "method_3954", at = @At("RETURN"), remap = false)
    private void outcast$restorePerspectiveAfterPlayerRender(Entity entity, double x, double y, double z,
            float yaw, float tickDelta, MatrixStack matrices,
            VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        if (outcast$previousPerspective == null) return;
        MinecraftClient.getInstance().options.setPerspective(outcast$previousPerspective);
        outcast$previousPerspective = null;
    }
}
