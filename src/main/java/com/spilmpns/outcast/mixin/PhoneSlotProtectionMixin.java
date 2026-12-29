package com.spilmpns.outcast.mixin;

import com.spilmpns.outcast.ModItems;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
public abstract class PhoneSlotProtectionMixin {
    @Inject(method = "canTakeItems", at = @At("HEAD"), cancellable = true)
    private void outcast$preventTakingPhone(PlayerEntity player,
            CallbackInfoReturnable<Boolean> cir) {
        ItemStack stack = ((Slot) (Object) this).getStack();
        if (stack.isOf(ModItems.PHONE)) {
            cir.setReturnValue(false);
        }
    }
}
