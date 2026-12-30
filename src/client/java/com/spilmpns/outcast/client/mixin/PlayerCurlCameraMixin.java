package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class PlayerCurlCameraMixin {
    @Inject(method = "method_18381", at = @At("RETURN"), cancellable = true, remap = false)
    private void outcast$lowerCameraWhileSeated(EntityPose pose, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientPlayerEntity && OutcastClient.isCurling()) {
            cir.setReturnValue(cir.getReturnValue() - 1.5F);
        }
    }
}
