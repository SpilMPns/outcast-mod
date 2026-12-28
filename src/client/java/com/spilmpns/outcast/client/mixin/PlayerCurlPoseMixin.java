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

        float curl = OutcastClient.getCurlProgress();
        if (curl <= 0.001F) return;
        float breathe = (float)Math.sin(animationProgress * 0.16F) * 0.025F * curl;

        model.body.pitch = outcast$lerp(model.body.pitch, -1.12F + breathe, curl);
        model.body.pivotY = outcast$lerp(model.body.pivotY, 1.8F, curl);
        model.body.pivotZ = outcast$lerp(model.body.pivotZ, 1.1F, curl);

        model.head.pitch = outcast$lerp(model.head.pitch, 0.78F, curl);
        model.head.pivotY = outcast$lerp(model.head.pivotY, 2.4F, curl);
        model.head.pivotZ = outcast$lerp(model.head.pivotZ, -1.4F, curl);

        model.rightArm.pitch = outcast$lerp(model.rightArm.pitch, -2.35F, curl);
        model.leftArm.pitch = outcast$lerp(model.leftArm.pitch, -2.35F, curl);
        model.rightArm.yaw = outcast$lerp(model.rightArm.yaw, -0.48F, curl);
        model.leftArm.yaw = outcast$lerp(model.leftArm.yaw, 0.48F, curl);
        model.rightArm.roll = outcast$lerp(model.rightArm.roll, 0.78F, curl);
        model.leftArm.roll = outcast$lerp(model.leftArm.roll, -0.78F, curl);
        model.rightArm.pivotY = outcast$lerp(model.rightArm.pivotY, 2.6F, curl);
        model.leftArm.pivotY = outcast$lerp(model.leftArm.pivotY, 2.6F, curl);
        model.rightArm.pivotZ = outcast$lerp(model.rightArm.pivotZ, -1.0F, curl);
        model.leftArm.pivotZ = outcast$lerp(model.leftArm.pivotZ, -1.0F, curl);

        model.rightLeg.pitch = outcast$lerp(model.rightLeg.pitch, -1.92F + breathe * 0.4F, curl);
        model.leftLeg.pitch = outcast$lerp(model.leftLeg.pitch, -1.92F - breathe * 0.4F, curl);
        model.rightLeg.yaw = outcast$lerp(model.rightLeg.yaw, -0.30F, curl);
        model.leftLeg.yaw = outcast$lerp(model.leftLeg.yaw, 0.30F, curl);
        model.rightLeg.pivotY = outcast$lerp(model.rightLeg.pivotY, 9.0F, curl);
        model.leftLeg.pivotY = outcast$lerp(model.leftLeg.pivotY, 9.0F, curl);
        model.rightLeg.pivotZ = outcast$lerp(model.rightLeg.pivotZ, -1.2F, curl);
        model.leftLeg.pivotZ = outcast$lerp(model.leftLeg.pivotZ, -1.2F, curl);
    }
}
