package com.spilmpns.outcast.mixin;

import com.spilmpns.outcast.RoofEventSystem;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks vehicle and mount use for survival/adventure players. */
@Mixin(Entity.class)
public abstract class PlayerComfortRestrictionMixin {
    private static final String OUTCAST$MESSAGE = "УБЕРИ СВОИ ГРЯЗНЫЕ РУКИ";

    @Inject(method = "startRiding(Lnet/minecraft/entity/Entity;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private void outcast$denyRiding(Entity vehicle, boolean force,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayerEntity player
                && !player.isCreative() && !player.isSpectator()
                && !RoofEventSystem.isVanillaPlayer(player)) {
            player.sendMessage(Text.literal(OUTCAST$MESSAGE), true);
            cir.setReturnValue(false);
        }
    }
}