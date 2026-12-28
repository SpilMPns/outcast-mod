package com.spilmpns.outcast.client.mixin;

import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BipedEntityModel.class)
public abstract class BipedCurlPoseMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setAngles", at = @At("TAIL"))
    private void outcast$curlIntoBall(LivingEntity entity, float limbAngle, float limbDistance,
                                      float animationProgress, float headYaw, float headPitch,
                                      CallbackInfo ci) {
        if (entity instanceof MobEntity mob) {
            float swing = mob.getHandSwingProgress(1.0F);
            if (swing > 0.05F) {
                // Biped mobs visibly drive a leg forward during the impact.
                rightLeg.pitch = -1.15F * (float) Math.sin(Math.sqrt(swing) * Math.PI);
            }
            return;
        }

        if (!(entity instanceof PlayerEntity player) || !player.isSneaking()) {
            return;
        }

        boolean threatened = !player.getWorld().getEntitiesByClass(
            MobEntity.class,
            player.getBoundingBox().expand(3.0),
            mob -> mob.isAlive() && !mob.isTeammate(player)
        ).isEmpty();

        if (!threatened) {
            return;
        }

        // A compact defensive posture: torso folds forward, knees tuck up,
        // and both arms cover the head/chest.
        body.pitch = -1.05F;
        head.pitch = 0.72F;
        rightArm.pitch = -2.35F;
        leftArm.pitch = -2.35F;
        rightArm.yaw = -0.28F;
        leftArm.yaw = 0.28F;
        rightLeg.pitch = -1.45F;
        leftLeg.pitch = -1.45F;
        rightLeg.yaw = -0.12F;
        leftLeg.yaw = 0.12F;
    }
}