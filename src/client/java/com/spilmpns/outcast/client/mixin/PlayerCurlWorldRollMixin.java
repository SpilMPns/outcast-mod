package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerCurlWorldRollMixin {
    // Apply the roll after vanilla has oriented the player by body yaw.
    // This makes the player's local left side point down regardless of yaw/camera orbit.
    @Inject(method = "method_4058", at = @At("TAIL"), remap = false)
    private void outcast$lockLeftSideDown(LivingEntity entity, MatrixStack matrices,
                                          float animationProgress, float bodyYaw,
                                          float tickDelta, float scale, CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity player) || !OutcastClient.isCurling(player)) return;

        // Move the entire curled pose ten model pixels downward.
        matrices.translate(0.0D, -0.625D, 0.0D);
        // Roll the whole pose around its local forward axis, after body yaw is applied.
        matrices.translate(0.0D, 0.9D, 0.0D);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90.0F));
        matrices.translate(0.0D, -0.9D, 0.0D);
    }
}
