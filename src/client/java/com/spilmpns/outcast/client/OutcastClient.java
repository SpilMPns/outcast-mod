package com.spilmpns.outcast.client;

import com.spilmpns.outcast.ModItems;
import com.spilmpns.outcast.SchoolNpcEntity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import com.spilmpns.outcast.client.gui.PhoneScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.particle.ParticleTypes;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.nio.file.Path;
import com.spilmpns.outcast.CurlPayload;
import com.spilmpns.outcast.CurlStatePayload;
import com.spilmpns.outcast.HarassmentStatePayload;
import com.spilmpns.outcast.HumiliationStatusPayload;
import com.spilmpns.outcast.RecordingStatePayload;
import com.spilmpns.outcast.PhonePhotoPayload;
import com.spilmpns.outcast.MobAnimationPayload;
import com.spilmpns.outcast.ShameEventPayload;
import com.spilmpns.outcast.BobInvitePayload;
import com.spilmpns.outcast.PhoneChoicePayload;
import com.spilmpns.outcast.PhoneDuelPayload;
import com.spilmpns.outcast.TestScenePayload;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.util.TypedActionResult;
import net.minecraft.entity.player.PlayerEntity;

public final class OutcastClient implements ClientModInitializer {
    private static KeyBinding curlKey;
    private static boolean previousCurlKey;
    private static boolean curling;
    private static boolean forcedCurl;
    private static boolean harassmentActive;
    private static boolean shameEventActive;
    private static boolean bobInviteAvailable;
    private static boolean bobChoicePhase;
    private static String bobMessage = "";
    private static boolean phoneDuelActive;
    private static boolean phoneDuelDraw;
    private static int iphoneDuelHealth;
    private static int samsungDuelHealth;
    private static String phoneDuelMessage = "";
    private static int bobNotificationTicks;
    private static String shameEventTitle = "";
    private static final Map<UUID, UrineEffect> urineEffects = new HashMap<>();
    private static final Map<UUID, Boolean> remoteCurlStates = new HashMap<>();
    private static final Map<Integer, Integer> mobAnimationPoses = new HashMap<>();
    private static RecordingLoopSound recordingLoopSound;
    private static Path activeWorldPhoneDirectory;

    private static void setRecordingLoop(boolean active) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (active) {
            if (recordingLoopSound == null || !client.getSoundManager().isPlaying(recordingLoopSound)) {
                recordingLoopSound = new RecordingLoopSound();
                client.getSoundManager().play(recordingLoopSound);
            }
        } else if (recordingLoopSound != null) {
            client.getSoundManager().stop(recordingLoopSound);
            recordingLoopSound = null;
        }
    }

    private static final class RecordingLoopSound extends AbstractSoundInstance {
        private RecordingLoopSound() {
            super(Identifier.of("outcast", "recording_loop"), SoundCategory.AMBIENT, Random.create());
            this.repeat = true;
            this.repeatDelay = 0;
            this.volume = 0.65F;
            this.pitch = 1.0F;
            this.relative = true;
        }
    }

    public static boolean hasBobInvite() { return bobInviteAvailable; }
    public static boolean isBobChoicePhase() { return bobChoicePhase; }
    public static String getBobMessage() { return bobMessage; }
    public static void testScene(int scene) {
        if (scene >= TestScenePayload.SHAME && scene <= TestScenePayload.ROOF && ClientPlayNetworking.canSend(TestScenePayload.ID)) {
            ClientPlayNetworking.send(new TestScenePayload(scene)); MinecraftClient.getInstance().setScreen(null);
        }
    }
    public static void chooseBobPhone(boolean choose) {
        if (ClientPlayNetworking.canSend(PhoneChoicePayload.ID)) {
            ClientPlayNetworking.send(new PhoneChoicePayload(choose));
        }
        if (MinecraftClient.getInstance().currentScreen != null) MinecraftClient.getInstance().setScreen(null);
    }
    public static boolean isCurling() { return curling; }
    public static boolean isCurling(PlayerEntity entity) {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        return client.player != null && (client.player.getUuid().equals(entity.getUuid())
            ? curling : remoteCurlStates.getOrDefault(entity.getUuid(), false));
    }
    public static boolean isHarassmentActive() { return harassmentActive; }
    public static boolean isNpcBullyingActive() { return harassmentActive || forcedCurl; }
    public static int getMobAnimationPose(MobEntity mob) {
        return mobAnimationPoses.getOrDefault(mob.getId(), 0);
    }
    public static boolean isMovementLocked() { return curling || (harassmentActive && !shameEventActive); }
    public static boolean hasUrineEffect(UUID playerId) { return urineEffects.containsKey(playerId); }
    public static int getUrineStage(UUID playerId) {
        UrineEffect effect = urineEffects.get(playerId);
        return effect == null ? 0 : effect.stage;
    }
    private static final class UrineEffect {
        private int remainingTicks;
        private final int stage;
        private UrineEffect(int remainingTicks, int stage) {
            this.remainingTicks = remainingTicks;
            this.stage = Math.max(1, Math.min(3, stage));
        }
    }
    public static void setHarassmentActive(boolean active) {
        harassmentActive = active;
    }
    @Override
    public void onInitializeClient() {
        // Register a renderer for the dedicated school NPC entity. The OUTCAST
        // renderer mixin replaces this Steve-compatible base model and texture
        // with each named character's individual skin during rendering.
        EntityRendererRegistry.register(SchoolNpcEntity.TYPE, context ->
            new MobEntityRenderer<SchoolNpcEntity, PlayerEntityModel<SchoolNpcEntity>>(
                context,
                new PlayerEntityModel<>(context.getPart(EntityModelLayers.PLAYER), false),
                0.5F
            ) {
                @Override
                public Identifier getTexture(SchoolNpcEntity entity) {
                    return Identifier.of("outcast", "textures/entity/npc/default.png");
                }
            });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null || client.player == null) {
                PhonePhotoCapture.cancelCapture();
                if (activeWorldPhoneDirectory != null) {
                    activeWorldPhoneDirectory = null;
                    PhoneHistory.clear();
                    PhonePhotoCapture.clearPhotos();
                }
                // Do not leak Bob's app/choice state from one world or server into another.
                bobInviteAvailable = false;
                bobChoicePhase = false;
                bobMessage = "";
                bobNotificationTicks = 0;
                phoneDuelActive = false;
                phoneDuelDraw = false;
                iphoneDuelHealth = 0;
                samsungDuelHealth = 0;
                phoneDuelMessage = "";
                shameEventActive = false;
                shameEventTitle = "";
                // Per-player visual states must not leak into another server/world.
                urineEffects.clear();
                remoteCurlStates.clear();
                mobAnimationPoses.clear();
                return;
            }

            Path worldDirectory = WorldPhoneStorage.directoryFor(client);
            if (!worldDirectory.equals(activeWorldPhoneDirectory)) {
                activeWorldPhoneDirectory = worldDirectory;
                PhoneHistory.load(worldDirectory);
                PhonePhotoCapture.loadSavedPhotos(worldDirectory.resolve("photos"));
            }
        });
        PhonePhotoCapture.initialize();
        ClientPlayNetworking.registerGlobalReceiver(ShameEventPayload.ID, (payload, context) ->
            context.client().execute(() -> {
                shameEventActive = payload.active();
                shameEventTitle = payload.title();
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(BobInvitePayload.ID, (payload, context) ->
            context.client().execute(() -> {
                bobInviteAvailable = payload.active();
                bobChoicePhase = payload.choicePhase();
                bobMessage = payload.message();
                if (payload.active()) bobNotificationTicks = 200;
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(PhoneDuelPayload.ID, (payload, context) ->
            context.client().execute(() -> {
                phoneDuelActive = payload.active();
                phoneDuelDraw = payload.draw();
                iphoneDuelHealth = Math.max(0, Math.min(100, payload.iphoneHealth()));
                samsungDuelHealth = Math.max(0, Math.min(100, payload.samsungHealth()));
                phoneDuelMessage = payload.message();
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(RecordingStatePayload.ID, (payload, context) ->
            context.client().execute(() -> setRecordingLoop(payload.active()))
        );
        ClientPlayNetworking.registerGlobalReceiver(com.spilmpns.outcast.PhoneNewsPayload.ID, (payload, context) ->
            context.client().execute(() -> {
                if (context.client().player != null
                        && context.client().player.getUuid().equals(payload.playerId())) {
                    PhoneHistory.add(payload.author(), payload.message());
                }
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(PhonePhotoPayload.ID, (payload, context) ->
            context.client().execute(() -> {
                if (context.client().player != null
                        && context.client().player.getUuid().equals(payload.playerId())) {
                    PhonePhotoCapture.request(payload.observerEntityId());
                }
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(MobAnimationPayload.ID, (payload, context) ->
            context.client().execute(() -> {
                if (payload.pose() <= 0) mobAnimationPoses.remove(payload.entityId());
                else mobAnimationPoses.put(payload.entityId(), payload.pose());
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(HumiliationStatusPayload.ID, (payload, context) ->
            context.client().execute(() -> {
                if (payload.active()) urineEffects.put(payload.playerId(), new UrineEffect(payload.durationTicks(), payload.stage()));
                else urineEffects.remove(payload.playerId());
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(CurlStatePayload.ID, (payload, context) ->
            context.client().execute(() -> {
                if (payload.curled()) remoteCurlStates.put(payload.playerId(), true);
                else remoteCurlStates.remove(payload.playerId());
            })
        );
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

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null) return;
            if (bobNotificationTicks > 0) {
                bobNotificationTicks--;
                int right = drawContext.getScaledWindowWidth() - 12;
                int left = right - 174;
                drawContext.fill(left, 14, right, 58, 0xE8171D27);
                drawContext.fill(left, 14, left + 3, 58, 0xFFB63B36);
                drawContext.fill(left + 10, 21, left + 34, 45, 0xFFB63B36);
                drawContext.drawCenteredTextWithShadow(client.textRenderer, net.minecraft.text.Text.literal("Б"), left + 22, 28, 0xFFFFFFFF);
                drawContext.drawTextWithShadow(client.textRenderer, "Боб", left + 42, 21, 0xFFFFC5A8);
                drawContext.drawTextWithShadow(client.textRenderer, "Новое сообщение", left + 42, 36, 0xFFE7EAF0);
            }
            if (phoneDuelActive || phoneDuelDraw) {
                int centerX = drawContext.getScaledWindowWidth() / 2;
                int centerY = drawContext.getScaledWindowHeight() / 2;
                int panelWidth = 250;
                int panelLeft = centerX - panelWidth / 2;
                int panelTop = centerY - 66;
                drawContext.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 132, 0xE8171D27);
                drawContext.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, 0xFFB63B36);
                drawContext.drawCenteredTextWithShadow(client.textRenderer,
                    net.minecraft.text.Text.literal(phoneDuelDraw ? "РЕЗУЛЬТАТ БОЯ" : "БИТВА ТЕЛЕФОНОВ"),
                    centerX, panelTop + 10, 0xFFFFD56A);
                Identifier iphoneTexture = Identifier.of("outcast", "textures/item/bully_phone.png");
                Identifier samsungTexture = Identifier.of("outcast", "textures/item/phone.png");
                drawContext.drawTexture(iphoneTexture, centerX - 92, panelTop + 32, 30, 30,
                    0.0F, 0.0F, 16, 16, 16, 16);
                drawContext.drawTexture(samsungTexture, centerX + 62, panelTop + 32, 30, 30,
                    0.0F, 0.0F, 16, 16, 16, 16);
                drawContext.drawTextWithShadow(client.textRenderer, "iPhone 17",
                    centerX - 104, panelTop + 66, 0xFFFFB8B8);
                drawContext.drawTextWithShadow(client.textRenderer, "Samsung S7 Edge",
                    centerX + 42, panelTop + 66, 0xFFB9D8FF);
                int barWidth = 102;
                drawContext.fill(centerX - 112, panelTop + 82, centerX - 10, panelTop + 89, 0xFF30343C);
                drawContext.fill(centerX + 10, panelTop + 82, centerX + 112, panelTop + 89, 0xFF30343C);
                drawContext.fill(centerX - 112, panelTop + 82,
                    centerX - 112 + barWidth * iphoneDuelHealth / 100, panelTop + 89, 0xFFCB4545);
                drawContext.fill(centerX + 10, panelTop + 82,
                    centerX + 10 + barWidth * samsungDuelHealth / 100, panelTop + 89, 0xFF4A9CD8);
                drawContext.drawCenteredTextWithShadow(client.textRenderer,
                    net.minecraft.text.Text.literal(phoneDuelMessage), centerX, panelTop + 105,
                    phoneDuelDraw ? 0xFFFFD56A : 0xFFE9EDF2);
            }
            if (shameEventActive && !shameEventTitle.isBlank()) {
                int width = client.textRenderer.getWidth(shameEventTitle);
                int x = (drawContext.getScaledWindowWidth() - width) / 2;
                int y = drawContext.getScaledWindowHeight() / 2 - 6;
                drawContext.fill(x - 18, y - 10, x + width + 18, y + 22, 0xD9000000);
                drawContext.fill(x - 18, y - 10, x + width + 18, y - 7, 0xFF9E1717);
                drawContext.drawTextWithShadow(client.textRenderer, shameEventTitle, x, y, 0xFFFF5555);
            }
            if (!harassmentActive) return;

            String hint = "Не бейте, лучше обоссыте! Z";
            int textWidth = client.textRenderer.getWidth(hint);
            int paddingX = 7;
            int paddingY = 5;
            int panelWidth = textWidth + paddingX * 2;
            int panelHeight = client.textRenderer.fontHeight + paddingY * 2;

            // Smooth breathing pulse: the panel continuously grows and shrinks.
            float animationTime = (client.world.getTime() % 40L) + tickCounter.getTickDelta(false);
            float pulse = (float) Math.sin(animationTime * Math.PI / 20.0);
            float scale = 1.0F + pulse * 0.075F;

            // Account for the rotated bounds so the panel stays fully on-screen.
            double radians = Math.toRadians(30.0);
            double rotatedWidth = Math.abs(Math.cos(radians)) * panelWidth
                + Math.abs(Math.sin(radians)) * panelHeight;
            double rotatedHeight = Math.abs(Math.sin(radians)) * panelWidth
                + Math.abs(Math.cos(radians)) * panelHeight;
            float centerX = (float) (drawContext.getScaledWindowWidth() - rotatedWidth * 1.075 / 2.0 - 12.0);
            float centerY = (float) (rotatedHeight * 1.075 / 2.0 + 8.0);

            var matrices = drawContext.getMatrices();
            matrices.push();
            matrices.translate(centerX, centerY, 0.0F);
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(-30.0F));
            matrices.scale(scale, scale, 1.0F);

            int left = -panelWidth / 2;
            int top = -panelHeight / 2;
            int right = left + panelWidth;
            int bottom = top + panelHeight;
            drawContext.fill(left, top, right, bottom, 0xC9000000);
            drawContext.fill(left, top, right, top + 2, 0xFFFFC928);
            drawContext.drawTextWithShadow(client.textRenderer, hint,
                -textWidth / 2, -client.textRenderer.fontHeight / 2, 0xFFFFE36E);
            matrices.pop();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                PhonePhotoCapture.cancelCapture();
                mobAnimationPoses.clear();
                setRecordingLoop(false);
                previousCurlKey = false;
                curling = false;
                forcedCurl = false;
                harassmentActive = false;
                shameEventActive = false;
                shameEventTitle = "";
                bobInviteAvailable = false;
                bobChoicePhase = false;
                bobMessage = "";
                phoneDuelActive = false;
                phoneDuelDraw = false;
                iphoneDuelHealth = 0;
                samsungDuelHealth = 0;
                phoneDuelMessage = "";
                urineEffects.clear();
                mobAnimationPoses.clear();
                return;
            }
            if (client.player.isDead()) {
                setRecordingLoop(false);
                if (curling && ClientPlayNetworking.canSend(CurlPayload.ID)) {
                    ClientPlayNetworking.send(new CurlPayload(false));
                }
                curling = false;
                forcedCurl = false;
                previousCurlKey = curlKey.isPressed();
                harassmentActive = false;
                return;
            }

            if (client.world != null) {
                for (var entry : new HashMap<>(urineEffects).entrySet()) {
                    int remaining = entry.getValue().remainingTicks - 1;
                    if (remaining <= 0) {
                        urineEffects.remove(entry.getKey());
                        continue;
                    }
                    entry.getValue().remainingTicks = remaining;
                    var affected = client.world.getPlayers().stream()
                        .filter(candidate -> candidate.getUuid().equals(entry.getKey()))
                        .findFirst().orElse(null);
                    if (affected == null || affected.age % 2 != 0) continue;
                    for (int i = 0; i < 4; i++) {
                        double angle = affected.age * 0.12 + i * Math.PI / 2.0;
                        double radius = 0.48;
                        double x = affected.getX() + Math.cos(angle) * radius;
                        double z = affected.getZ() + Math.sin(angle) * radius;
                        double y = affected.getY() + 0.15 + affected.getRandom().nextDouble() * 1.45;
                        client.world.addParticle(ParticleTypes.FALLING_HONEY, x, y, z,
                            Math.cos(angle) * 0.008, -0.015, Math.sin(angle) * 0.008);
                    }

                    // At the final stage, show bubbles rising from the player's mouth
                    // to make the suffocation countdown visible to every client.
                    if (entry.getValue().stage == 3) {
                        double mouthX = affected.getX() + (affected.getRandom().nextDouble() - 0.5) * 0.16;
                        double mouthY = affected.getY() + affected.getHeight() * 0.82;
                        double mouthZ = affected.getZ() + (affected.getRandom().nextDouble() - 0.5) * 0.16;
                        client.world.addParticle(ParticleTypes.BUBBLE, mouthX, mouthY, mouthZ,
                            (affected.getRandom().nextDouble() - 0.5) * 0.012,
                            0.035 + affected.getRandom().nextDouble() * 0.02,
                            (affected.getRandom().nextDouble() - 0.5) * 0.012);
                    }
                }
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