package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import com.spilmpns.outcast.client.animation.CurlAnimationConfig;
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
        if (!(entity instanceof PlayerEntity)) return;
        BipedEntityModel<?> model = (BipedEntityModel<?>)(Object)this;

        float curl = OutcastClient.getCurlProgress();
        if (curl <= 0.001F) return;

        CurlAnimationConfig.Pose pose = CurlAnimationConfig.getPose();
        CurlAnimationConfig.Part body = pose.body;
        CurlAnimationConfig.Part head = pose.head;
        CurlAnimationConfig.Part rightArm = pose.rightArm;
        CurlAnimationConfig.Part leftArm = pose.leftArm;
        CurlAnimationConfig.Part rightLeg = pose.rightLeg;
        CurlAnimationConfig.Part leftLeg = pose.leftLeg;
        float breathe = (float)Math.sin(animationProgress * 0.16F) * 0.025F * curl;

        // Transform offsets and target rotations are loaded from the Blockbench animation JSON.
        model.body.setPivot(body.x * curl, body.y * curl, body.z * curl);
        model.head.setPivot(head.x * curl, head.y * curl, head.z * curl);
        model.rightArm.setPivot(-5.0F + rightArm.x * curl, 2.0F + rightArm.y * curl, rightArm.z * curl);
        model.leftArm.setPivot(5.0F + leftArm.x * curl, 2.0F + leftArm.y * curl, leftArm.z * curl);
        model.rightLeg.setPivot(-1.9F + rightLeg.x * curl, 12.0F + rightLeg.y * curl, rightLeg.z * curl);
        model.leftLeg.setPivot(1.9F + leftLeg.x * curl, 12.0F + leftLeg.y * curl, leftLeg.z * curl);

        model.body.pitch = outcast$lerp(model.body.pitch, body.rotX + breathe, curl);
        model.body.yaw = outcast$lerp(model.body.yaw, body.rotY, curl);
        model.body.roll = outcast$lerp(model.body.roll, body.rotZ, curl);

        model.head.pitch = outcast$lerp(model.head.pitch, head.rotX, curl);
        model.head.yaw = outcast$lerp(model.head.yaw, head.rotY, curl);
        model.head.roll = outcast$lerp(model.head.roll, head.rotZ, curl);

        model.rightArm.pitch = outcast$lerp(model.rightArm.pitch, rightArm.rotX, curl);
        model.rightArm.yaw = outcast$lerp(model.rightArm.yaw, rightArm.rotY, curl);
        model.rightArm.roll = outcast$lerp(model.rightArm.roll, rightArm.rotZ, curl);
        model.leftArm.pitch = outcast$lerp(model.leftArm.pitch, leftArm.rotX, curl);
        model.leftArm.yaw = outcast$lerp(model.leftArm.yaw, leftArm.rotY, curl);
        model.leftArm.roll = outcast$lerp(model.leftArm.roll, leftArm.rotZ, curl);

        model.rightLeg.pitch = outcast$lerp(model.rightLeg.pitch, rightLeg.rotX, curl);
        model.rightLeg.yaw = outcast$lerp(model.rightLeg.yaw, rightLeg.rotY, curl);
        model.rightLeg.roll = outcast$lerp(model.rightLeg.roll, rightLeg.rotZ, curl);
        model.leftLeg.pitch = outcast$lerp(model.leftLeg.pitch, leftLeg.rotX, curl);
        model.leftLeg.yaw = outcast$lerp(model.leftLeg.yaw, leftLeg.rotY, curl);
        model.leftLeg.roll = outcast$lerp(model.leftLeg.roll, leftLeg.rotZ, curl);

        outcast$syncSecondLayer((PlayerEntityModel)(Object)this);
    }
}
