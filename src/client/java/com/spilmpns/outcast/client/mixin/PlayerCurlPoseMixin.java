package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityModel.class)
public abstract class PlayerCurlPoseMixin {
    private static float outcast$lerp(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    private static void outcast$syncSecondLayer(PlayerEntityModel model) {
        model.hat.copyTransform(model.head);
        model.jacket.copyTransform(model.body);
        model.leftSleeve.copyTransform(model.leftArm);
        model.rightSleeve.copyTransform(model.rightArm);
        model.leftPants.copyTransform(model.leftLeg);
        model.rightPants.copyTransform(model.rightLeg);
    }

    @Inject(method = "method_17087", at = @At("HEAD"), remap = false)
    private void outcast$resetCustomPivots(LivingEntity entity, float limbAngle, float limbDistance,
                                           float animationProgress, float headYaw, float headPitch,
                                           CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity)) return;
        BipedEntityModel<?> model = (BipedEntityModel<?>)(Object)this;
        model.body.setPivot(0.0F, 0.0F, 0.0F);
        model.head.setPivot(0.0F, 0.0F, 0.0F);
        model.rightArm.setPivot(-5.0F, 2.0F, 0.0F);
        model.leftArm.setPivot(5.0F, 2.0F, 0.0F);
        model.rightLeg.setPivot(-1.9F, 12.0F, 0.0F);
        model.leftLeg.setPivot(1.9F, 12.0F, 0.0F);
    }

    @Inject(method = "method_17087", at = @At("TAIL"), remap = false)
    private void outcast$applyPlayerPose(LivingEntity entity, float limbAngle, float limbDistance,
                                         float animationProgress, float headYaw, float headPitch,
                                         CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity player)) return;
        BipedEntityModel<?> model = (BipedEntityModel<?>)(Object)this;

        float curl = OutcastClient.getCurlProgress();
        if (player.isSwimming() && !player.isTouchingWater()) {
            model.body.pitch = -1.5708F;
            model.head.pitch = 0.12F;
            model.rightArm.pitch = curl > 0.01F ? -1.15F : -0.35F;
            model.leftArm.pitch = curl > 0.01F ? -1.15F : -0.35F;
            model.rightArm.yaw = -0.15F;
            model.leftArm.yaw = 0.15F;
            model.rightArm.roll = curl > 0.01F ? 0.72F : 0.0F;
            model.leftArm.roll = curl > 0.01F ? -0.72F : 0.0F;
            model.rightLeg.pitch = curl > 0.01F ? -0.85F : 0.25F;
            model.leftLeg.pitch = curl > 0.01F ? -0.85F : 0.25F;
            outcast$syncSecondLayer((PlayerEntityModel)(Object)this);
            return;
        }
        if (curl <= 0.001F) return;
        float breathe = (float)Math.sin(animationProgress * 0.16F) * 0.025F * curl;

        model.body.pitch = outcast$lerp(model.body.pitch, -1.12F + breathe, curl);

        model.head.pitch = outcast$lerp(model.head.pitch, 0.78F, curl);

        model.rightArm.pitch = outcast$lerp(model.rightArm.pitch, -2.35F, curl);
        model.leftArm.pitch = outcast$lerp(model.leftArm.pitch, -2.35F, curl);
        model.rightArm.yaw = outcast$lerp(model.rightArm.yaw, -0.48F, curl);
        model.leftArm.yaw = outcast$lerp(model.leftArm.yaw, 0.48F, curl);
        model.rightArm.roll = outcast$lerp(model.rightArm.roll, 0.78F, curl);
        model.leftArm.roll = outcast$lerp(model.leftArm.roll, -0.78F, curl);

        model.rightLeg.pitch = outcast$lerp(model.rightLeg.pitch, -1.92F + breathe * 0.4F, curl);
        model.leftLeg.pitch = outcast$lerp(model.leftLeg.pitch, -1.92F - breathe * 0.4F, curl);
        model.rightLeg.yaw = outcast$lerp(model.rightLeg.yaw, -0.30F, curl);
        model.leftLeg.yaw = outcast$lerp(model.leftLeg.yaw, 0.30F, curl);
        outcast$syncSecondLayer((PlayerEntityModel)(Object)this);
    }
}
