package com.spilmpns.outcast.client;

import com.spilmpns.outcast.ModItems;
import com.spilmpns.outcast.client.gui.PhoneScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.util.TypedActionResult;

public final class OutcastClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PhoneHistory.load();

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            String text = message.getString();
            if (text.startsWith("📱 ")) {
                PhoneHistory.add(text.substring("📱 ".length()));
            }
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            var stack = player.getStackInHand(hand);
            if (!stack.isOf(ModItems.PHONE)) {
                return TypedActionResult.pass(stack);
            }

            if (world.isClient) {
                net.minecraft.client.MinecraftClient.getInstance().setScreen(new PhoneScreen());
                return TypedActionResult.success(stack, true);
            }
            return TypedActionResult.pass(stack);
        });
    }
}