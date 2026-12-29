package com.spilmpns.outcast.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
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
    private static Entity cameraToRestore;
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

    public static void request(int observerEntityId) { requestedObserverEntityId = observerEntityId; }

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
            requestedObserverEntityId = -1;
            return;
        }
        if (cameraToRestore != null || requestedObserverEntityId < 0 || client.getCameraEntity() != client.player) return;
        Entity entity = client.world.getEntityById(requestedObserverEntityId);
        requestedObserverEntityId = -1;
        if (!(entity instanceof MobEntity observer) || !observer.isAlive()) return;

        cameraToRestore = client.getCameraEntity();
        observerBeingAimed = observer;
        oldYaw = observer.getYaw();
        oldPitch = observer.getPitch();
        oldPrevYaw = observer.prevYaw;
        oldPrevPitch = observer.prevPitch;
        oldHeadYaw = observer.getHeadYaw();
        oldBodyYaw = observer.bodyYaw;

        var target = client.player.getBoundingBox().getCenter();
        var delta = target.subtract(observer.getCameraPosVec(1.0F));
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float)(Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float pitch = (float)-Math.toDegrees(Math.atan2(delta.y, horizontal));
        observer.setYaw(yaw);
        observer.setPitch(pitch);
        // Camera rotation is interpolated; synchronize previous angles to avoid a half-turn screenshot.
        observer.prevYaw = yaw;
        observer.prevPitch = pitch;
        observer.setHeadYaw(yaw);
        observer.bodyYaw = yaw;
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
            if (observerBeingAimed != null) {
                observerBeingAimed.setYaw(oldYaw);
                observerBeingAimed.setPitch(oldPitch);
                observerBeingAimed.setHeadYaw(oldHeadYaw);
                observerBeingAimed.bodyYaw = oldBodyYaw;
            }
            if (client.player != null && cameraToRestore != null) client.setCameraEntity(cameraToRestore);
            cameraToRestore = null;
            observerBeingAimed = null;
        }
    }

    public static List<Photo> getPhotos() { return List.copyOf(PHOTOS); }
    public static Photo getPhoto(String fileName) {
        for (Photo photo : PHOTOS) if (photo.fileName().equals(fileName)) return photo;
        return null;
    }
}
