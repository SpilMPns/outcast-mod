package com.spilmpns.outcast.client;

import com.spilmpns.outcast.ModItems;
import com.spilmpns.outcast.client.gui.PhoneScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import com.spilmpns.outcast.CurlPayload;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.util.TypedActionResult;

public final class OutcastClient implements ClientModInitializer {
    private static KeyBinding curlKey;
    private static boolean previousCurlKey;
    private static boolean curling;

    public static boolean isCurling() { return curling; }
    @Override
    public void onInitializeClient() {
        PhoneHistory.load();
        curlKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.outcast.curl", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, "category.outcast.controls"
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                previousCurlKey = false;
                curling = false;
                return;
            }
            boolean pressed = curlKey.isPressed();
            if (pressed != previousCurlKey) {
                previousCurlKey = pressed;
                curling = pressed;
                if (ClientPlayNetworking.canSend(CurlPayload.ID)) {
                    ClientPlayNetworking.send(new CurlPayload(pressed));
                }
            }
        });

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