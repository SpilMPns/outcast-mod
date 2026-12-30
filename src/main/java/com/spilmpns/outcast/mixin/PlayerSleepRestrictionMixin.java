package com.spilmpns.outcast.mixin;

import com.mojang.datafixers.util.Either;
import com.spilmpns.outcast.RoofEventSystem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks sleeping for survival/adventure players. */
@Mixin(PlayerEntity.class)
public abstract class PlayerSleepRestrictionMixin {
    @Inject(method = "trySleep(Lnet/minecraft/util/math/BlockPos;)Lcom/mojang/datafixers/util/Either;",
            at = @At("HEAD"), cancellable = true)
    private void outcast$denySleeping(BlockPos pos,
            CallbackInfoReturnable<Either<PlayerEntity.SleepFailureReason, Unit>> cir) {
        if ((Object) this instanceof ServerPlayerEntity player
                && !player.isCreative() && !player.isSpectator()
                && !RoofEventSystem.isVanillaPlayer(player)) {
            player.sendMessage(Text.literal("УБЕРИ СВОИ ГРЯЗНЫЕ РУКИ"), true);
            cir.setReturnValue(Either.left(PlayerEntity.SleepFailureReason.OTHER_PROBLEM));
        }
    }
}