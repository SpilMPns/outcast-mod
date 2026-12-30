package com.spilmpns.outcast.mixin;

import com.spilmpns.outcast.OutcastMod;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the compact server collision box while preserving the approved curl pose. */
@Mixin(LivingEntity.class)
public abstract class PlayerCurlDimensionsMixin {
    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void outcast$compactServerCurlDimensions(EntityPose pose,
            CallbackInfoReturnable<EntityDimensions> cir) {
        if ((Object) this instanceof ServerPlayerEntity player && OutcastMod.isCurled(player)) {
            cir.setReturnValue(EntityDimensions.changing(0.6F, 0.6F).withEyeHeight(1.27F));
        }
    }
}
