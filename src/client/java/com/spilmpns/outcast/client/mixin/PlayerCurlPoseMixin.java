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

        // Move every body part down by exactly 8 model pixels while seated.
        model.body.setPivot(0.0F, 8.0F, 0.0F);
        model.head.setPivot(0.0F, 8.0F, 0.0F);
        model.rightArm.setPivot(-5.0F, 10.0F, 0.0F);
        model.leftArm.setPivot(5.0F, 10.0F, 0.0F);
        model.rightLeg.setPivot(-1.9F, 20.0F, 0.0F);
        model.leftLeg.setPivot(1.9F, 20.0F, 0.0F);

        // Match vanilla BipedEntityModel riding pose (used by players in boats).
        // Keep the model's normal pivots; vanilla riding changes limb rotations,
        // not the distance between the legs.
        model.body.pitch = 0.0F;
        model.body.yaw = 0.0F;
        model.body.roll = 0.0F;

        model.rightArm.pitch = -0.62831855F;
        model.leftArm.pitch = -0.62831855F;
        model.rightArm.yaw = 0.0F;
        model.leftArm.yaw = 0.0F;
        model.rightArm.roll = 0.0F;
        model.leftArm.roll = 0.0F;

        model.rightLeg.pitch = -1.4137167F;
        model.rightLeg.yaw = 0.31415927F;
        model.rightLeg.roll = 0.07853982F;
        model.leftLeg.pitch = -1.4137167F;
        model.leftLeg.yaw = -0.31415927F;
        model.leftLeg.roll = -0.07853982F;

        outcast$syncSecondLayer(model);
    }
}
