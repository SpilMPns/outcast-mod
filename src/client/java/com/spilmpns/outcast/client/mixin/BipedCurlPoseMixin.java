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

    @Inject(method = "method_17087", at = @At("TAIL"), remap = false)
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

        if (!(entity instanceof PlayerEntity player)) {
            return;
        }

        // The theft event temporarily sets the player to the swimming pose on
        // dry land. Render that state as a prone knockdown instead of a swim.
        if (player.isSwimming() && !player.isTouchingWater()) {
            body.pitch = -1.5708F;
            head.pitch = 0.0F;
            rightArm.pitch = -0.35F;
            leftArm.pitch = -0.35F;
            rightArm.yaw = -0.15F;
            leftArm.yaw = 0.15F;
            rightLeg.pitch = 0.25F;
            leftLeg.pitch = 0.25F;
            return;
        }

        if (!player.isSneaking()) return;

        boolean threatened = !player.getWorld().getEntitiesByClass(
            MobEntity.class,
            player.getBoundingBox().expand(3.0),
            mob -> mob.isAlive() && !mob.isTeammate(player)
        ).isEmpty();

        if (!threatened) return;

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