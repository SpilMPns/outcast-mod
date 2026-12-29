package com.spilmpns.outcast.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Player attacks still produce the normal hit feedback, but never reduce mob health.
 */
@Mixin(LivingEntity.class)
public abstract class PlayerMobDamageImmunityMixin {
    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void outcast$cancelPlayerDamageToMobs(DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof MobEntity mob
                && source.getAttacker() instanceof PlayerEntity
                && !mob.getWorld().isClient) {
            // Status 2 plays the standard hurt animation/sound on clients.
            mob.getWorld().sendEntityStatus(mob, (byte) 2);
            cir.setReturnValue(true);
        }
    }
}
