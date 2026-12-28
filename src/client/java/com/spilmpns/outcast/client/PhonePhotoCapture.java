package com.spilmpns.outcast.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;

/** Temporarily renders one world frame from an observer mob and stores it as a phone photo. */
public final class PhonePhotoCapture {
    private static int requestedObserverEntityId = -1;
    private static Entity cameraToRestore;
    private static Identifier photoTexture;
    private static int photoWidth;
    private static int photoHeight;

    private PhonePhotoCapture() {}

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(PhonePhotoCapture::beginCaptureWhenReady);
        WorldRenderEvents.END.register(context -> finishCapture());
    }

    public static void request(int observerEntityId) {
        requestedObserverEntityId = observerEntityId;
    }

    private static void beginCaptureWhenReady(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            requestedObserverEntityId = -1;
            cameraToRestore = null;
            return;
        }
        if (cameraToRestore != null || requestedObserverEntityId < 0) return;
        if (client.getCameraEntity() != client.player) return;

        Entity entity = client.world.getEntityById(requestedObserverEntityId);
        requestedObserverEntityId = -1;
        if (!(entity instanceof MobEntity observer) || !observer.isAlive()) return;

        cameraToRestore = client.getCameraEntity();
        client.setCameraEntity(observer);
    }

    private static void finishCapture() {
        if (cameraToRestore == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        try {
            if (client.world != null && client.player != null) {
                var image = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
                photoWidth = image.getWidth();
                photoHeight = image.getHeight();

                if (photoTexture != null) {
                    client.getTextureManager().destroyTexture(photoTexture);
                }
                photoTexture = client.getTextureManager().registerDynamicTexture(
                    "outcast_mob_photo", new NativeImageBackedTexture(image)
                );
                PhoneHistory.add("[Снимок] Мобы сделали фотографию с точки наблюдателя.");
            }
        } catch (Exception exception) {
            System.err.println("[OUTCAST] Could not capture mob POV photo: " + exception.getMessage());
        } finally {
            if (client.player != null) {
                client.setCameraEntity(cameraToRestore);
            }
            cameraToRestore = null;
        }
    }

    public static Identifier getPhotoTexture() {
        return photoTexture;
    }

    public static int getPhotoWidth() {
        return photoWidth;
    }

    public static int getPhotoHeight() {
        return photoHeight;
    }
}
