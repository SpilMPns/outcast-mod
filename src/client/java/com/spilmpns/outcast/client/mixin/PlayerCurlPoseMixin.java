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
        if (!OutcastClient.isCurling()) return;

        PlayerEntityModel model = (PlayerEntityModel)(Object)this;

        // Lower the complete curled pose by five additional model pixels.
        model.body.setPivot(0.0F, 13.0F, 0.0F);
        model.head.setPivot(0.0F, 13.0F, 0.0F);
        model.rightArm.setPivot(-5.0F, 15.0F, 0.0F);
        model.leftArm.setPivot(5.0F, 15.0F, 0.0F);
        model.rightLeg.setPivot(-1.9F, 25.0F, 0.0F);
        model.leftLeg.setPivot(1.9F, 25.0F, 0.0F);

        // A fetal curl: round the back forward and tuck the chin toward the knees.
        // Positive torso pitch bends the front of the torso down instead of arching backward.
        model.body.pitch = 1.20F;
        model.body.yaw = 0.0F;
        model.body.roll = 0.0F;

        model.head.pitch = 0.50F;
        model.head.yaw = 0.0F;
        model.head.roll = 0.0F;

        // Keep the forearms raised close to the head, protecting the face.
        model.rightArm.pitch = -2.35F;
        model.leftArm.pitch = -2.35F;
        model.rightArm.yaw = 0.28F;
        model.leftArm.yaw = -0.28F;
        model.rightArm.roll = 0.18F;
        model.leftArm.roll = -0.18F;

        // Draw both thighs and lower legs tightly toward the abdomen.
        model.rightLeg.pitch = -2.35F;
        model.leftLeg.pitch = -2.35F;
        model.rightLeg.yaw = 0.22F;
        model.leftLeg.yaw = -0.22F;
        model.rightLeg.roll = 0.10F;
        model.leftLeg.roll = -0.10F;

        outcast$syncSecondLayer(model);
    }
}
