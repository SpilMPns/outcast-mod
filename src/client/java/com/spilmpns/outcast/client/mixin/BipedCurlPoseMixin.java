package com.spilmpns.outcast.client.mixin;

import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Best-effort kick animation for mobs whose renderer uses the base biped
 * setAngles implementation. Player posture is handled separately.
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedCurlPoseMixin {
    @Inject(method = "method_17087", at = @At("TAIL"), remap = false)
    private void outcast$animateKick(LivingEntity entity, float limbAngle, float limbDistance,
                                     float animationProgress, float headYaw, float headPitch,
                                     CallbackInfo ci) {
        if (!(entity instanceof MobEntity mob)) return;

        BipedEntityModel<?> model = (BipedEntityModel<?>)(Object)this;
        float swing = mob.getHandSwingProgress(1.0F);
        if (swing <= 0.05F) return;

        float kick = (float) Math.sin(Math.sqrt(swing) * Math.PI);
        model.rightLeg.pitch = -1.15F * kick;
        model.leftLeg.pitch = 0.30F * kick;
    }
}
