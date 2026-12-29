package com.spilmpns.outcast.mixin;

import com.mojang.datafixers.util.Either;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks the player from using vehicles, mounts, and beds during OUTCAST harassment. */
@Mixin(Entity.class)
public abstract class PlayerComfortRestrictionMixin {
    private static final String OUTCAST$MESSAGE = "УБЕРИ СВОИ ГРЯЗНЫЕ РУКИ";

    @Inject(method = "startRiding(Lnet/minecraft/entity/Entity;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private void outcast$denyRiding(Entity vehicle, boolean force,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayerEntity player
                && !player.isCreative() && !player.isSpectator()) {
            player.sendMessage(Text.literal(OUTCAST$MESSAGE), true);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "trySleep(Lnet/minecraft/util/math/BlockPos;)Lcom/mojang/datafixers/util/Either;",
            at = @At("HEAD"), cancellable = true)
    private void outcast$denySleeping(BlockPos pos,
            CallbackInfoReturnable<Either<PlayerEntity.SleepFailureReason, Unit>> cir) {
        if ((Object) this instanceof ServerPlayerEntity player
                && !player.isCreative() && !player.isSpectator()) {
            player.sendMessage(Text.literal(OUTCAST$MESSAGE), true);
            cir.setReturnValue(Either.left(PlayerEntity.SleepFailureReason.OTHER_PROBLEM));
        }
    }
}
