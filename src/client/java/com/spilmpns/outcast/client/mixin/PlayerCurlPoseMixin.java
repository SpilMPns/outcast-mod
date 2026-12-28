package com.spilmpns.outcast.client.mixin;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * PlayerEntityModel overrides BipedEntityModel#setAngles, so the player's
 * curl and knockdown poses must be injected into PlayerEntityModel itself.
 */
@Mixin(PlayerEntityModel.class)
public abstract class PlayerCurlPoseMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "method_17087", at = @At("TAIL"), remap = false)
    private void outcast$applyPlayerPose(LivingEntity entity, float limbAngle, float limbDistance,
                                         float animationProgress, float headYaw, float headPitch,
                                         CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity player)) return;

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
