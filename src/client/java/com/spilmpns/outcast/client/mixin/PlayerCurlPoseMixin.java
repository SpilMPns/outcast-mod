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
        if (curl <= 0.001F) return;

        float breathe = (float)Math.sin(animationProgress * 0.16F) * 0.025F * curl;
        // Render-only vertical offset: lower the curled pose onto the block surface.
        float seatDrop = 2.0F * curl;

        // Move the joints toward the center as the player curls up. Pivots are
        // assigned from fixed vanilla values every frame, so they cannot drift.
        model.body.setPivot(0.0F, outcast$lerp(0.0F, 1.0F, curl) + 4.0F * curl + seatDrop, 0.0F);
        model.head.setPivot(0.0F, outcast$lerp(0.0F, 2.2F, curl) + 4.0F * curl + seatDrop, outcast$lerp(0.0F, -1.7F, curl));
        model.rightArm.setPivot(-5.0F, outcast$lerp(2.0F, 3.2F, curl) + 4.0F * curl + seatDrop, outcast$lerp(0.0F, -1.1F, curl));
        model.leftArm.setPivot(5.0F, outcast$lerp(2.0F, 3.2F, curl) + 4.0F * curl + seatDrop, outcast$lerp(0.0F, -1.1F, curl));
        // Seated lower-body placement: both thighs stay close together and
        // the knees bend forward like the vanilla riding/sitting pose.
        model.rightLeg.setPivot(outcast$lerp(-1.9F, -0.95F, curl),
            outcast$lerp(12.0F, 11.5F, curl) + 4.0F * curl + seatDrop,
            outcast$lerp(0.0F, -0.15F, curl));
        model.leftLeg.setPivot(outcast$lerp(1.9F, 0.95F, curl),
            outcast$lerp(12.0F, 11.5F, curl) + 4.0F * curl + seatDrop,
            outcast$lerp(0.0F, -0.15F, curl));

        // A compact defensive ball rather than the horizontal swimming/fall pose.
        model.body.pitch = outcast$lerp(model.body.pitch, -0.58F + breathe, curl);
        model.body.yaw = outcast$lerp(model.body.yaw, 0.0F, curl);
        model.body.roll = outcast$lerp(model.body.roll, 0.0F, curl);

        model.head.pitch = outcast$lerp(model.head.pitch, 0.88F, curl);
        model.head.yaw = outcast$lerp(model.head.yaw, 0.0F, curl);
        model.head.roll = outcast$lerp(model.head.roll, 0.0F, curl);

        model.rightArm.pitch = outcast$lerp(model.rightArm.pitch, -1.72F, curl);
        model.leftArm.pitch = outcast$lerp(model.leftArm.pitch, -1.72F, curl);
        model.rightArm.yaw = outcast$lerp(model.rightArm.yaw, -0.62F, curl);
        model.leftArm.yaw = outcast$lerp(model.leftArm.yaw, 0.62F, curl);
        model.rightArm.roll = outcast$lerp(model.rightArm.roll, 0.55F, curl);
        model.leftArm.roll = outcast$lerp(model.leftArm.roll, -0.55F, curl);

        // Match the vanilla seated leg bend, but reduce the outward spread
        // so the knees and lower legs remain pressed close together.
        model.rightLeg.pitch = outcast$lerp(model.rightLeg.pitch, -1.4137167F, curl);
        model.leftLeg.pitch = outcast$lerp(model.leftLeg.pitch, -1.4137167F, curl);
        model.rightLeg.yaw = outcast$lerp(model.rightLeg.yaw, -0.10F, curl);
        model.leftLeg.yaw = outcast$lerp(model.leftLeg.yaw, 0.10F, curl);
        model.rightLeg.roll = outcast$lerp(model.rightLeg.roll, -0.035F, curl);
        model.leftLeg.roll = outcast$lerp(model.leftLeg.roll, 0.035F, curl);

        outcast$syncSecondLayer((PlayerEntityModel)(Object)this);
    }
}
