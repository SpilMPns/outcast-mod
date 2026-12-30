package com.spilmpns.outcast.mixin;

import com.spilmpns.outcast.ModItems;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.collection.DefaultedList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerInventory.class)
public abstract class PhoneInventoryDeathMixin {
    @Shadow @Final public DefaultedList<ItemStack> main;
    @Shadow @Final public DefaultedList<ItemStack> armor;
    @Shadow @Final public DefaultedList<ItemStack> offHand;
    @Shadow public int selectedSlot;

    @Unique private ItemStack outcast$savedPhone = ItemStack.EMPTY;

    @Inject(method = "dropAll", at = @At("HEAD"))
    private void outcast$removePhoneBeforeDeathDrops(CallbackInfo ci) {
        outcast$savedPhone = ItemStack.EMPTY;
        outcast$saveAndClearPhone(main);
        outcast$saveAndClearPhone(armor);
        outcast$saveAndClearPhone(offHand);
    }

    @Inject(method = "dropAll", at = @At("TAIL"))
    private void outcast$restorePhoneToHandAfterDeathDrops(CallbackInfo ci) {
        if (outcast$savedPhone.isEmpty()) return;

        int handSlot = Math.max(0, Math.min(8, selectedSlot));
        if (!main.get(handSlot).isEmpty()) {
            int emptySlot = main.indexOf(ItemStack.EMPTY);
            if (emptySlot >= 0) handSlot = emptySlot;
        }

        // Death drops the remaining inventory before this TAIL injection.
        // Put the protected phone directly into the selected hotbar slot so it
        // is immediately visible in the player's main hand after respawning.
        main.set(handSlot, outcast$savedPhone);
        selectedSlot = handSlot;
        outcast$savedPhone = ItemStack.EMPTY;
    }

    @Unique
    private void outcast$saveAndClearPhone(DefaultedList<ItemStack> inventory) {
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.get(slot);
            if (!stack.isOf(ModItems.PHONE)) continue;
            if (outcast$savedPhone.isEmpty()) {
                outcast$savedPhone = stack.copy();
            }
            inventory.set(slot, ItemStack.EMPTY);
        }
    }
}
