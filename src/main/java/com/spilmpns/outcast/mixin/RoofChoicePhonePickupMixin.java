package com.spilmpns.outcast.mixin;

import com.spilmpns.outcast.RoofEventSystem;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class RoofChoicePhonePickupMixin {
    @Inject(method = "onPlayerCollision", at = @At("HEAD"), cancellable = true)
    private void outcast$handleGroundPhoneChoice(PlayerEntity player, CallbackInfo ci) {
        ItemEntity item = (ItemEntity) (Object) this;
        if (!RoofEventSystem.isGroundChoicePhone(item)) return;

        if (player instanceof ServerPlayerEntity serverPlayer) {
            RoofEventSystem.onGroundChoicePhonePickup(serverPlayer, item);
        }
        // Only the designated leader can collect these special items. The
        // collision itself is the choice action; the unchosen phone is removed
        // when the global result is committed.
        ci.cancel();
    }
}
