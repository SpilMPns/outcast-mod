package com.spilmpns.outcast.mixin;

import com.spilmpns.outcast.ModItems;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.collection.DefaultedList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerEntity.class)
public abstract class PhoneRespawnMixin {
    @Inject(method = "copyFrom(Lnet/minecraft/server/network/ServerPlayerEntity;Z)V",
            at = @At("TAIL"))
    private void outcast$carryPhoneIntoRespawn(ServerPlayerEntity oldPlayer, boolean alive,
                                               CallbackInfo ci) {
        PlayerInventory oldInventory = oldPlayer.getInventory();
        ItemStack phone = outcast$takePhone(oldInventory);
        if (phone.isEmpty()) return;

        PlayerInventory newInventory = ((ServerPlayerEntity) (Object) this).getInventory();
        outcast$clearPhones(newInventory);

        int handSlot = Math.max(0, Math.min(8, newInventory.selectedSlot));
        ItemStack displaced = newInventory.main.get(handSlot);
        if (!displaced.isEmpty()) {
            int emptySlot = newInventory.getEmptySlot();
            if (emptySlot >= 0 && emptySlot != handSlot) {
                newInventory.main.set(emptySlot, displaced);
            } else {
                // Keep the existing item safe if the inventory is completely full.
                int fallback = outcast$firstEmpty(newInventory.main);
                if (fallback >= 0 && fallback != handSlot) {
                    newInventory.main.set(fallback, displaced);
                } else {
                    newInventory.offHand.set(0, displaced);
                }
            }
        }

        newInventory.main.set(handSlot, phone);
        newInventory.selectedSlot = handSlot;
        newInventory.markDirty();
    }

    @Unique
    private static ItemStack outcast$takePhone(PlayerInventory inventory) {
        ItemStack found = outcast$takePhoneFromList(inventory.main);
        if (found.isEmpty()) found = outcast$takePhoneFromList(inventory.armor);
        if (found.isEmpty()) found = outcast$takePhoneFromList(inventory.offHand);
        return found;
    }

    @Unique
    private static ItemStack outcast$takePhoneFromList(DefaultedList<ItemStack> stacks) {
        ItemStack found = ItemStack.EMPTY;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (!stack.isOf(ModItems.PHONE)) continue;
            if (found.isEmpty()) found = stack.copy();
            stacks.set(i, ItemStack.EMPTY);
        }
        return found;
    }

    @Unique
    private static void outcast$clearPhones(PlayerInventory inventory) {
        outcast$takePhoneFromList(inventory.main);
        outcast$takePhoneFromList(inventory.armor);
        outcast$takePhoneFromList(inventory.offHand);
    }

    @Unique
    private static int outcast$firstEmpty(DefaultedList<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            if (stacks.get(i).isEmpty()) return i;
        }
        return -1;
    }
}
