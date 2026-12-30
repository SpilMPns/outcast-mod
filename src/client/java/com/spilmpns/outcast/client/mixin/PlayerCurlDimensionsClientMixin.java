package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps client-side player collision dimensions in sync with the server curl state. */
@Mixin(LivingEntity.class)
public abstract class PlayerCurlDimensionsClientMixin {
    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void outcast$compactClientCurlDimensions(EntityPose pose,
            CallbackInfoReturnable<EntityDimensions> cir) {
        if ((Object) this instanceof PlayerEntity player && OutcastClient.isCurling(player)) {
            cir.setReturnValue(EntityDimensions.changing(0.6F, 0.6F).withEyeHeight(1.27F));
        }
    }
}
