package com.spilmpns.outcast.mixin;

import com.spilmpns.outcast.OutcastMod;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageTracker;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DamageTracker.class)
public abstract class DamageTrackerDeathMessageMixin {
    @Shadow @Final private LivingEntity entity;

    @Inject(method = "getDeathMessage", at = @At("RETURN"), cancellable = true)
    private void outcast$customizeDeathMessage(CallbackInfoReturnable<Text> cir) {
        if (entity instanceof ServerPlayerEntity player) {
            Text customMessage = OutcastMod.getOutcastDeathMessage(player);
            if (customMessage != null) {
                cir.setReturnValue(customMessage);
            }
        }
    }
}
