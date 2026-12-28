package com.spilmpns.outcast.client.animation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Reads the Blockbench Bedrock animation JSON shipped in assets/outcast/animations.
 * The file is deliberately data-only so pose edits do not require Java changes.
 */
public final class CurlAnimationConfig {
    private static final Identifier ANIMATION_ID = Identifier.of("outcast", "animations/curl.animation.json");
    private static Pose pose = Pose.defaults();
    private static boolean loaded;

    private CurlAnimationConfig() {}

    public static void load(MinecraftClient client) {
        if (loaded || client == null || client.getResourceManager() == null) return;
        loaded = true;
        try (var resource = client.getResourceManager().getResource(ANIMATION_ID).orElse(null)) {
            if (resource == null) {
                System.err.println("[OUTCAST] Curl animation JSON not found; using built-in fallback pose.");
                return;
            }
            try (var reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject animations = root.getAsJsonObject("animations");
                JsonObject animation = animations.getAsJsonObject("animation.outcast.curl");
                JsonObject bones = animation.getAsJsonObject("bones");
                Pose loadedPose = Pose.defaults();
                loadedPose.body.read(bones, "body");
                loadedPose.head.read(bones, "head");
                loadedPose.rightArm.read(bones, "rightArm");
                loadedPose.leftArm.read(bones, "leftArm");
                loadedPose.rightLeg.read(bones, "rightLeg");
                loadedPose.leftLeg.read(bones, "leftLeg");
                pose = loadedPose;
                System.out.println("[OUTCAST] Loaded editable curl animation from " + ANIMATION_ID);
            }
        } catch (Exception exception) {
            System.err.println("[OUTCAST] Could not read curl animation JSON; using fallback pose: " + exception.getMessage());
        }
    }

    public static Pose getPose() {
        return pose;
    }

    public static final class Pose {
        public final Part body = new Part();
        public final Part head = new Part();
        public final Part rightArm = new Part();
        public final Part leftArm = new Part();
        public final Part rightLeg = new Part();
        public final Part leftLeg = new Part();

        private static Pose defaults() {
            Pose result = new Pose();
            result.body.set(0, 1, 0, -33.231F, 0, 0);
            result.head.set(0, 2.2F, -1.7F, 50.420F, 0, 0);
            result.rightArm.set(0, 1.2F, -1.1F, -98.522F, -35.523F, 31.513F);
            result.leftArm.set(0, 1.2F, -1.1F, -98.522F, 35.523F, -31.513F);
            result.rightLeg.set(-0.95F, -0.5F, -0.15F, -81.0F, -5.730F, -2.005F);
            result.leftLeg.set(0.95F, -0.5F, -0.15F, -81.0F, 5.730F, 2.005F);
            return result;
        }
    }

    public static final class Part {
        public float x, y, z;
        public float rotX, rotY, rotZ;

        private void set(float x, float y, float z, float rotX, float rotY, float rotZ) {
            this.x = x; this.y = y; this.z = z;
            this.rotX = (float)Math.toRadians(rotX);
            this.rotY = (float)Math.toRadians(rotY);
            this.rotZ = (float)Math.toRadians(rotZ);
        }

        private void read(JsonObject bones, String boneName) {
            JsonObject bone = bones.getAsJsonObject(boneName);
            if (bone == null) return;
            float[] position = readVector(bone.get("position"), new float[]{x, y, z});
            float[] rotation = readVector(bone.get("rotation"), new float[]{
                (float)Math.toDegrees(rotX), (float)Math.toDegrees(rotY), (float)Math.toDegrees(rotZ)
            });
            set(position[0], position[1], position[2], rotation[0], rotation[1], rotation[2]);
        }

        private static float[] readVector(JsonElement element, float[] fallback) {
            if (element == null || element.isJsonNull()) return fallback;
            JsonElement value = element;
            if (value.isJsonObject()) {
                JsonObject keyframes = value.getAsJsonObject();
                if (keyframes.has("0.0")) value = keyframes.get("0.0");
                else if (keyframes.has("0")) value = keyframes.get("0");
                else {
                    Map.Entry<String, JsonElement> first = keyframes.entrySet().stream().findFirst().orElse(null);
                    if (first == null) return fallback;
                    value = first.getValue();
                }
                if (value.isJsonObject()) {
                    JsonObject keyframe = value.getAsJsonObject();
                    value = keyframe.has("post") ? keyframe.get("post") :
                        keyframe.has("pre") ? keyframe.get("pre") : value;
                }
            }
            if (!value.isJsonArray() || value.getAsJsonArray().size() < 3) return fallback;
            return new float[]{
                value.getAsJsonArray().get(0).getAsFloat(),
                value.getAsJsonArray().get(1).getAsFloat(),
                value.getAsJsonArray().get(2).getAsFloat()
            };
        }
    }
}
