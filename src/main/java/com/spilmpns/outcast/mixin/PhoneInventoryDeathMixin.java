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

    @Unique private ItemStack outcast$savedPhone = ItemStack.EMPTY;
    @Unique private int outcast$savedPhoneList = -1;
    @Unique private int outcast$savedPhoneSlot = -1;

    @Inject(method = "dropAll", at = @At("HEAD"))
    private void outcast$removePhoneBeforeDeathDrops(CallbackInfo ci) {
        outcast$savedPhone = ItemStack.EMPTY;
        outcast$savedPhoneList = -1;
        outcast$savedPhoneSlot = -1;

        outcast$saveAndClearPhone(main, 0);
        outcast$saveAndClearPhone(armor, 1);
        outcast$saveAndClearPhone(offHand, 2);
    }

    @Inject(method = "dropAll", at = @At("TAIL"))
    private void outcast$restorePhoneAfterDeathDrops(CallbackInfo ci) {
        if (outcast$savedPhone.isEmpty()) return;

        DefaultedList<ItemStack> destination = switch (outcast$savedPhoneList) {
            case 1 -> armor;
            case 2 -> offHand;
            default -> main;
        };
        int slot = outcast$savedPhoneSlot;
        if (slot < 0 || slot >= destination.size() || !destination.get(slot).isEmpty()) {
            slot = destination.indexOf(ItemStack.EMPTY);
        }
        if (slot < 0) slot = 0;
        destination.set(slot, outcast$savedPhone);
        outcast$savedPhone = ItemStack.EMPTY;
        outcast$savedPhoneList = -1;
        outcast$savedPhoneSlot = -1;
    }

    @Unique
    private void outcast$saveAndClearPhone(DefaultedList<ItemStack> inventory, int listId) {
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.get(slot);
            if (!stack.isOf(ModItems.PHONE)) continue;
            if (outcast$savedPhone.isEmpty()) {
                outcast$savedPhone = stack.copy();
                outcast$savedPhoneList = listId;
                outcast$savedPhoneSlot = slot;
            }
            inventory.set(slot, ItemStack.EMPTY);
        }
    }
}
