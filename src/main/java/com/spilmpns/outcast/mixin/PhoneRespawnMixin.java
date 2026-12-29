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
        PlayerInventory newInventory = ((ServerPlayerEntity) (Object) this).getInventory();
        ItemStack phone = outcast$takePhone(newInventory);
        if (phone.isEmpty()) phone = outcast$takePhone(oldPlayer.getInventory());
        if (phone.isEmpty()) return;

        int handSlot = Math.max(0, Math.min(8, newInventory.selectedSlot));
        ItemStack displaced = newInventory.main.get(handSlot);
        if (!displaced.isEmpty()) {
            if (!outcast$putInFirstEmpty(newInventory, displaced)) {
                // If every slot is occupied, use vanilla's safe offer-or-drop
                // behavior rather than silently deleting the displaced item.
                newInventory.offerOrDrop(displaced);
            }
        }

        newInventory.main.set(handSlot, phone);
        newInventory.selectedSlot = handSlot;
        newInventory.markDirty();
    }

    @Unique
    private static ItemStack outcast$takePhone(PlayerInventory inventory) {
        ItemStack found = outcast$takePhoneFromList(inventory.main);
        ItemStack armorPhone = outcast$takePhoneFromList(inventory.armor);
        ItemStack offhandPhone = outcast$takePhoneFromList(inventory.offHand);
        if (found.isEmpty()) found = armorPhone;
        if (found.isEmpty()) found = offhandPhone;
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
    private static boolean outcast$putInFirstEmpty(PlayerInventory inventory, ItemStack stack) {
        int slot = outcast$firstEmpty(inventory.main);
        if (slot >= 0) {
            inventory.main.set(slot, stack);
            return true;
        }
        slot = outcast$firstEmpty(inventory.armor);
        if (slot >= 0) {
            inventory.armor.set(slot, stack);
            return true;
        }
        slot = outcast$firstEmpty(inventory.offHand);
        if (slot >= 0) {
            inventory.offHand.set(slot, stack);
            return true;
        }
        return false;
    }

    @Unique
    private static int outcast$firstEmpty(DefaultedList<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            if (stacks.get(i).isEmpty()) return i;
        }
        return -1;
    }
}
