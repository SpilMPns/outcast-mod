package com.spilmpns.outcast.mixin;

import com.spilmpns.outcast.RoofEventSystem;
import com.spilmpns.outcast.SchoolNpcEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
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

        PlayerEntity directAttacker = source.getAttacker() instanceof PlayerEntity player
            ? player : null;
        PlayerEntity projectileOwner = source.getSource() instanceof ProjectileEntity projectile
            && projectile.getOwner() instanceof PlayerEntity player ? player : null;

        // Named school characters are protected story NPCs in every outcome.
        if (mob instanceof SchoolNpcEntity && (directAttacker != null || projectileOwner != null)) {
            mob.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 4, false, false, true));
            cir.setReturnValue(true);
            return;
        }

        // Once a player chooses the iPhone outcome, ordinary mob combat returns
        // to vanilla. Creative/spectator players are also never restricted.
        if (directAttacker instanceof ServerPlayerEntity player
                && (player.isCreative() || player.isSpectator() || RoofEventSystem.isVanillaPlayer(player))) return;
        if (projectileOwner instanceof ServerPlayerEntity player
                && (player.isCreative() || player.isSpectator() || RoofEventSystem.isVanillaPlayer(player))) return;

        if (directAttacker != null || projectileOwner != null) {
            // Cancel health subtraction for this hit. Vanilla hurt status is sent
            // explicitly so the mob still flashes red and plays its hurt feedback.
            mob.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 4, false, false, true));
            cir.setReturnValue(true);
        }
    }
}
