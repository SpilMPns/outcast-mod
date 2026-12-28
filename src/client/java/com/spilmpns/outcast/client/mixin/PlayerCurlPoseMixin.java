package com.spilmpns.outcast.client.mixin;

import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * PlayerEntityModel overrides BipedEntityModel#setAngles, so the player's
 * curl and knockdown poses must be injected into PlayerEntityModel itself.
 * Model parts are accessed through its BipedEntityModel superclass; normal
 * bytecode remapping handles those field references without shadow refmaps.
 */
@Mixin(PlayerEntityModel.class)
public abstract class PlayerCurlPoseMixin {
    @Inject(method = "method_17087", at = @At("TAIL"), remap = false)
    private void outcast$applyPlayerPose(LivingEntity entity, float limbAngle, float limbDistance,
                                         float animationProgress, float headYaw, float headPitch,
                                         CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity player)) return;

        BipedEntityModel<?> model = (BipedEntityModel<?>)(Object)this;

        if (player.isSwimming() && !player.isTouchingWater()) {
            model.body.pitch = -1.5708F;
            model.head.pitch = 0.0F;
            model.rightArm.pitch = -0.35F;
            model.leftArm.pitch = -0.35F;
            model.rightArm.yaw = -0.15F;
            model.leftArm.yaw = 0.15F;
            model.rightLeg.pitch = 0.25F;
            model.leftLeg.pitch = 0.25F;
            return;
        }

        if (!OutcastClient.isHarassmentActive() || !OutcastClient.isCurling()) return;

        // Compact defensive ball: torso folds forward, knees tuck inward,
        // and both forearms shield the head. A tiny breathing pulse keeps it alive.
        float breathe = (float) Math.sin(animationProgress * 0.18F) * 0.035F;
        model.body.pitch = -1.28F + breathe;
        model.head.pitch = 0.82F;
        model.head.pivotY = 2.5F;
        model.head.pivotZ = -1.2F;
        model.rightArm.pitch = -2.65F;
        model.leftArm.pitch = -2.65F;
        model.rightArm.yaw = -0.62F;
        model.leftArm.yaw = 0.62F;
        model.rightArm.roll = 0.78F;
        model.leftArm.roll = -0.78F;
        model.rightArm.pivotY = 1.4F;
        model.leftArm.pivotY = 1.4F;
        model.rightArm.pivotZ = -1.0F;
        model.leftArm.pivotZ = -1.0F;
        model.rightLeg.pitch = -2.15F;
        model.leftLeg.pitch = -2.15F;
        model.rightLeg.yaw = -0.42F;
        model.leftLeg.yaw = 0.42F;
        model.rightLeg.pivotY = 9.0F;
        model.leftLeg.pivotY = 9.0F;
        model.rightLeg.pivotZ = -1.6F;
        model.leftLeg.pivotZ = -1.6F;
    }
}
