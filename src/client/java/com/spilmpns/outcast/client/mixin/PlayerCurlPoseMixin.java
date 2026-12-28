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

        if (!OutcastClient.isCurling()) return;

        model.body.pitch = -1.05F;
        model.head.pitch = 0.72F;
        model.rightArm.pitch = -2.35F;
        model.leftArm.pitch = -2.35F;
        model.rightArm.yaw = -0.28F;
        model.leftArm.yaw = 0.28F;
        model.rightLeg.pitch = -1.45F;
        model.leftLeg.pitch = -1.45F;
        model.rightLeg.yaw = -0.12F;
        model.leftLeg.yaw = 0.12F;
    }
}
