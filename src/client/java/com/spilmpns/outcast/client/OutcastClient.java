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
import com.spilmpns.outcast.HarassmentStatePayload;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.util.TypedActionResult;

public final class OutcastClient implements ClientModInitializer {
    private static KeyBinding curlKey;
    private static boolean previousCurlKey;
    private static boolean curling;
    private static boolean forcedCurl;
    private static boolean harassmentActive;

    public static boolean isCurling() { return curling; }
    public static boolean isHarassmentActive() { return harassmentActive; }
    public static boolean isMovementLocked() { return harassmentActive || curling; }
    public static void setHarassmentActive(boolean active) {
        harassmentActive = active;
    }
    @Override
    public void onInitializeClient() {
        PhoneHistory.load();
        ClientPlayNetworking.registerGlobalReceiver(HarassmentStatePayload.ID, (payload, context) ->
            context.client().execute(() -> {
                setHarassmentActive(payload.active());
                if (payload.forceCurl()) {
                    forcedCurl = true;
                    curling = true;
                    previousCurlKey = curlKey != null && curlKey.isPressed();
                } else if (payload.forceUncurl()) {
                    forcedCurl = false;
                    curling = false;
                    previousCurlKey = curlKey != null && curlKey.isPressed();
                    if (ClientPlayNetworking.canSend(CurlPayload.ID)) {
                        ClientPlayNetworking.send(new CurlPayload(false));
                    }
                }
            })
        );
        curlKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.outcast.curl", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, "category.outcast.controls"
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                previousCurlKey = false;
                curling = false;
                forcedCurl = false;
                harassmentActive = false;
                return;
            }
            if (client.player.isDead()) {
                if (curling && ClientPlayNetworking.canSend(CurlPayload.ID)) {
                    ClientPlayNetworking.send(new CurlPayload(false));
                }
                curling = false;
                forcedCurl = false;
                previousCurlKey = curlKey.isPressed();
                harassmentActive = false;
                return;
            }

            boolean pressed = curlKey.isPressed();
            if (forcedCurl) {
                curling = true;
                previousCurlKey = pressed;
                return;
            }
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