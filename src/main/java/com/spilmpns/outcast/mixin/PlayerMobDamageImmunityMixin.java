package com.spilmpns.outcast.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Player attacks keep the normal hurt feedback, but mob health is restored/
 * protected from every direct or player-owned projectile hit.
 */
@Mixin(LivingEntity.class)
public abstract class PlayerMobDamageImmunityMixin {
    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void outcast$restoreMobHealthAfterPlayerHit(DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof MobEntity mob) || mob.getWorld().isClient) {
            return;
        }

        boolean directPlayerHit = source.getAttacker() instanceof PlayerEntity;
        boolean playerProjectileHit = source.getSource() instanceof ProjectileEntity projectile
                && projectile.getOwner() instanceof PlayerEntity;

        if (directPlayerHit || playerProjectileHit) {
            // Cancel health subtraction for this hit. Vanilla hurt status is sent
            // explicitly so the mob still flashes red and plays its hurt feedback.
            float healthBeforeHit = mob.getHealth();
            mob.setHealth(healthBeforeHit);
            mob.getWorld().sendEntityStatus(mob, (byte) 2);
            cir.setReturnValue(true);
        }
    }
}
