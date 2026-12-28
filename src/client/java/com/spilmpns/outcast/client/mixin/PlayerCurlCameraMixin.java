package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerCurlCameraMixin {
    @Inject(method = "getStandingEyeHeight", at = @At("RETURN"), cancellable = true)
    private void outcast$lowerCameraWhileSeated(CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientPlayerEntity && OutcastClient.isCurling()) {
            cir.setReturnValue(cir.getReturnValue() - 0.5F);
        }
    }
}
