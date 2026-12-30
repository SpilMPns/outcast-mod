package com.spilmpns.outcast.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;
import net.minecraft.client.texture.NativeImage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Persistent photo gallery captured from a visible observer mob. */
public final class PhonePhotoCapture {
    private static int requestedObserverEntityId = -1;
    private static int requestWaitTicks;
    private static Entity cameraToRestore;
    private static Perspective perspectiveToRestore;
    private static MobEntity observerBeingAimed;
    private static float oldYaw, oldPitch, oldPrevYaw, oldPrevPitch, oldHeadYaw, oldBodyYaw;
    private static final List<Photo> PHOTOS = new ArrayList<>();
    private static Path photoDirectory;
    private static int photoSequence;

    public record Photo(Identifier texture, int width, int height, String fileName) {}
    private PhonePhotoCapture() {}

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(PhonePhotoCapture::beginCaptureWhenReady);
        WorldRenderEvents.END.register(context -> finishCapture());
    }

    public static void request(int observerEntityId) {
        requestedObserverEntityId = observerEntityId;
        requestWaitTicks = 0;
    }

    /** Switches the gallery to the selected world's private photo directory. */
    public static void loadSavedPhotos(Path directory) {
        clearPhotos();
        photoDirectory = directory;
        photoSequence = 0;
        MinecraftClient client = MinecraftClient.getInstance();
        try {
            Files.createDirectories(photoDirectory);
            try (Stream<Path> paths = Files.list(photoDirectory)) {
                paths.filter(path -> path.getFileName().toString().toLowerCase().endsWith(".png"))
                    .sorted(Comparator.comparingLong(path -> path.toFile().lastModified()))
                    .forEach(path -> {
                        try {
                            NativeImage image;
                            try (var input = Files.newInputStream(path)) {
                                image = NativeImage.read(input);
                            }
                            int width = image.getWidth(), height = image.getHeight();
                            Identifier id = client.getTextureManager().registerDynamicTexture(
                                "outcast_saved_photo_" + (++photoSequence), new NativeImageBackedTexture(image));
                            PHOTOS.add(new Photo(id, width, height, path.getFileName().toString()));
                        } catch (IOException exception) {
                            System.err.println("[OUTCAST] Could not load saved photo: " + exception.getMessage());
                        }
                    });
            }
        } catch (IOException exception) {
            System.err.println("[OUTCAST] Could not scan photo folder: " + exception.getMessage());
        }
    }

    public static void clearPhotos() {
        MinecraftClient client = MinecraftClient.getInstance();
        for (Photo photo : PHOTOS) client.getTextureManager().destroyTexture(photo.texture());
        PHOTOS.clear();
        photoDirectory = null;
    }

    private static void beginCaptureWhenReady(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            cancelCapture();
            requestedObserverEntityId = -1;
            requestWaitTicks = 0;
            return;
        }
        if (cameraToRestore != null || requestedObserverEntityId < 0 || client.getCameraEntity() != client.player) return;
        Entity entity = client.world.getEntityById(requestedObserverEntityId);
        if (entity == null) {
            // The server packet can arrive just before the mob is tracked on this client.
            if (++requestWaitTicks < 40) return;
            requestedObserverEntityId = -1;
            requestWaitTicks = 0;
            return;
        }
        requestedObserverEntityId = -1;
        requestWaitTicks = 0;
        if (!(entity instanceof MobEntity observer) || !observer.isAlive()
                || observer.squaredDistanceTo(client.player) < 9.0
                || observer.squaredDistanceTo(client.player) > 256.0
                || !observer.canSee(client.player)) return;

        cameraToRestore = client.getCameraEntity();
        perspectiveToRestore = client.options.getPerspective();
        client.options.setPerspective(Perspective.FIRST_PERSON);
        observerBeingAimed = observer;
        oldYaw = observer.getYaw();
        oldPitch = observer.getPitch();
        oldPrevYaw = observer.prevYaw;
        oldPrevPitch = observer.prevPitch;
        oldHeadYaw = observer.getHeadYaw();
        oldBodyYaw = observer.bodyYaw;

        // Aim at the player's upper torso rather than the feet or bounding-box midpoint.
        // This keeps the whole player model in frame for observers at different heights.
        observer.lookAtEntity(client.player, 360.0F, 360.0F);
        float yaw = observer.getYaw();
        float pitch = observer.getPitch();
        // Camera and body rotations are interpolated independently; synchronize them for the capture frame.
        observer.prevYaw = yaw;
        observer.prevPitch = pitch;
        observer.setHeadYaw(yaw);
        observer.prevHeadYaw = yaw;
        observer.bodyYaw = yaw;
        observer.prevBodyYaw = yaw;
        // Keep the mob camera in first person. The player renderer mixin temporarily
        // bypasses the local-player first-person visibility check only during capture.
        client.setCameraEntity(observer);
    }

    private static void finishCapture() {
        if (cameraToRestore == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        try {
            if (client.world != null && client.player != null && observerBeingAimed != null
                && observerBeingAimed.isAlive()) {
                Path expectedPhotoDirectory = WorldPhoneStorage.directoryFor(client).resolve("photos");
                if (photoDirectory == null || !photoDirectory.equals(expectedPhotoDirectory)) {
                    loadSavedPhotos(expectedPhotoDirectory);
                }
                NativeImage image = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
                Files.createDirectories(photoDirectory);
                String fileName = "mob-photo-" + System.currentTimeMillis() + "-" + (++photoSequence) + ".png";
                Path file = photoDirectory.resolve(fileName);
                image.writeTo(file);
                int width = image.getWidth(), height = image.getHeight();
                Identifier textureId = client.getTextureManager().registerDynamicTexture(
                    "outcast_mob_photo_" + photoSequence, new NativeImageBackedTexture(image));
                PHOTOS.add(new Photo(textureId, width, height, fileName));
                PhoneHistory.addPhoto(observerBeingAimed.getType().getName().getString(),
                    "Сделал(а) снимок изгойской хроники.", fileName);
            }
        } catch (Exception exception) {
            System.err.println("[OUTCAST] Could not capture mob POV photo: " + exception.getMessage());
        } finally {
            cancelCapture();
        }
    }

    /**
     * Restores all temporary camera and observer state, including when a world is
     * unloaded before the render callback gets a chance to finish the screenshot.
     */
    public static void cancelCapture() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (observerBeingAimed != null) {
            observerBeingAimed.setYaw(oldYaw);
            observerBeingAimed.setPitch(oldPitch);
            observerBeingAimed.prevYaw = oldPrevYaw;
            observerBeingAimed.prevPitch = oldPrevPitch;
            observerBeingAimed.setHeadYaw(oldHeadYaw);
            observerBeingAimed.prevHeadYaw = oldHeadYaw;
            observerBeingAimed.bodyYaw = oldBodyYaw;
            observerBeingAimed.prevBodyYaw = oldBodyYaw;
        }
        if (client.player != null && cameraToRestore != null) {
            client.setCameraEntity(cameraToRestore);
        }
        if (perspectiveToRestore != null) {
            client.options.setPerspective(perspectiveToRestore);
        }
        requestedObserverEntityId = -1;
        requestWaitTicks = 0;
        perspectiveToRestore = null;
        cameraToRestore = null;
        observerBeingAimed = null;
    }

    public static boolean isCaptureInProgress() {
        return cameraToRestore != null && observerBeingAimed != null;
    }

    public static List<Photo> getPhotos() { return List.copyOf(PHOTOS); }
    public static Photo getPhoto(String fileName) {
        for (Photo photo : PHOTOS) if (photo.fileName().equals(fileName)) return photo;
        return null;
    }
}
