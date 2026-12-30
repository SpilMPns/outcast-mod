package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.ModItems;
import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Scene-specific poses for humanoid mob models.
 * Phone observers hold the phone while shifting into a staged kicking stance;
 * the bully uses a cross-body slap, then holds both hands low during humiliation.
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedCurlPoseMixin {
    @Inject(method = "method_17087", at = @At("TAIL"), remap = false)
    private void outcast$animateScenePose(LivingEntity entity, float limbAngle, float limbDistance,
                                          float animationProgress, float headYaw, float headPitch,
                                          CallbackInfo ci) {
        if (!(entity instanceof MobEntity mob)) return;

        BipedEntityModel<?> model = (BipedEntityModel<?>)(Object)this;
        int scenePose = OutcastClient.getMobAnimationPose(mob);

        // A filming mob visibly braces its phone and repeatedly kicks forward.
        if (mob.getMainHandStack().isOf(ModItems.PHONE)) {
            float kick = Math.max(0.0F, (float)Math.sin(mob.age * 0.20F));
            model.body.pitch = -0.06F * kick;
            model.rightArm.pitch = -1.05F;
            model.rightArm.yaw = -0.24F;
            model.rightArm.roll = 0.10F;
            model.leftArm.pitch = -0.18F;
            model.leftArm.yaw = 0.12F;
            model.rightLeg.pitch = -1.35F * kick;
            model.leftLeg.pitch = 0.08F * kick;
            return;
        }

        if (scenePose == 2) {
            // Urination scene: hands stay together low in front of the pelvis.
            float idle = (float)Math.sin(animationProgress * 0.12F) * 0.025F;
            model.body.pitch = 0.04F;
            model.rightArm.pitch = -0.62F + idle;
            model.leftArm.pitch = -0.62F + idle;
            model.rightArm.yaw = -0.22F;
            model.leftArm.yaw = 0.22F;
            model.rightArm.roll = 0.12F;
            model.leftArm.roll = -0.12F;
            model.rightLeg.pitch = 0.0F;
            model.leftLeg.pitch = 0.0F;
            return;
        }

        if (scenePose == 1) {
            float swing = mob.getHandSwingProgress(1.0F);
            if (swing <= 0.05F) {
                model.body.yaw = 0.0F;
                return;
            }

            // A slap sweeps one arm across the body instead of extending a foot.
            float slap = (float)Math.sin(Math.sqrt(swing) * Math.PI);
            model.body.yaw = -0.32F * slap;
            model.body.pitch = 0.08F * slap;
            model.rightArm.pitch = -1.55F * slap;
            model.rightArm.yaw = -0.78F * slap;
            model.rightArm.roll = 0.38F * slap;
            model.leftArm.pitch = -0.28F * slap;
            model.leftArm.yaw = 0.10F * slap;
            model.leftArm.roll = -0.12F * slap;
            model.rightLeg.pitch = -0.12F * slap;
            return;
        }
    }
}
