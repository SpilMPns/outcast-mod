package com.spilmpns.outcast;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModItems {
    /** The player's exclusive OUTCAST phone. */
    public static final Item PHONE = Registry.register(
        Registries.ITEM,
        Identifier.of(OutcastMod.MOD_ID, "phone"),
        new Item(new Item.Settings().maxCount(1))
    );

    /** Premium phone used by bullying mobs while filming the player. */
    public static final Item BULLY_PHONE = Registry.register(
        Registries.ITEM,
        Identifier.of(OutcastMod.MOD_ID, "bully_phone"),
        new Item(new Item.Settings().maxCount(1))
    );

    public static final Item TOMATO = Registry.register(
        Registries.ITEM,
        Identifier.of(OutcastMod.MOD_ID, "tomato"),
        new Item(new Item.Settings().maxCount(16))
    );

    private ModItems() {}

    public static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            entries.add(PHONE);
            entries.add(TOMATO);
        });
    }
}