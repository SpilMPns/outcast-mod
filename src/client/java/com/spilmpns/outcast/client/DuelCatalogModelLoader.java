package com.spilmpns.outcast.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Runtime loader for the original Duel Avatar catalog. Each catalog cube is
 * converted to an independent ModelPart so its UV, pivot, rotation, mirror,
 * scale and dilation remain separate instead of being flattened into a Steve
 * skin layout.
 */
public final class DuelCatalogModelLoader {
    private static final Identifier CATALOG = Identifier.of("outcast", "duel_models.json.gz");
    private static final Map<String, JsonObject> DEFINITIONS = new HashMap<>();
    private static boolean loaded;

    private DuelCatalogModelLoader() {}

    private static synchronized void loadCatalog() {
        if (loaded) return;
        loaded = true;
        try {
            Resource resource = MinecraftClient.getInstance().getResourceManager()
                .getResource(CATALOG).orElse(null);
            if (resource == null) {
                System.err.println("[OUTCAST] Missing duel model catalog: " + CATALOG);
                return;
            }
            try (var input = new GZIPInputStream(resource.getInputStream());
                 var reader = new InputStreamReader(input)) {
                JsonArray entries = JsonParser.parseReader(reader).getAsJsonArray();
                for (JsonElement element : entries) {
                    JsonObject definition = element.getAsJsonObject();
                    DEFINITIONS.put(definition.get("id").getAsString(), definition);
                }
            }
            System.out.println("[OUTCAST] Loaded " + DEFINITIONS.size() + " duel avatar definitions");
        } catch (Exception exception) {
            DEFINITIONS.clear();
            System.err.println("[OUTCAST] Could not load duel model catalog");
            exception.printStackTrace();
        }
    }

    public static String entityId(String translationKey) {
        int separator = translationKey.lastIndexOf('.');
        return separator >= 0 ? translationKey.substring(separator + 1) : translationKey;
    }

    public static boolean hasDefinition(String translationKey) {
        loadCatalog();
        return DEFINITIONS.containsKey(entityId(translationKey));
    }

    public static Identifier textureFor(String translationKey) {
        loadCatalog();
        JsonObject definition = DEFINITIONS.get(entityId(translationKey));
        if (definition != null && definition.has("texture")
                && !definition.get("texture").isJsonNull()) {
            String texture = definition.get("texture").getAsString();
            if (texture.startsWith("minecraft:")) {
                return Identifier.of(texture.substring("minecraft:".length()));
            }
            return Identifier.of(texture);
        }
        return NpcSkinTextures.forTranslationKey(translationKey);
    }

    public static <T extends LivingEntity> PlayerEntityModel<T> createModel(String translationKey) {
        loadCatalog();
        JsonObject definition = DEFINITIONS.get(entityId(translationKey));
        if (definition == null) return null;

        int textureWidth = definition.has("textureWidth")
            ? definition.get("textureWidth").getAsInt() : 64;
        int textureHeight = definition.has("textureHeight")
            ? definition.get("textureHeight").getAsInt() : 64;

        ModelData modelData = new ModelData();
        ModelPartData root = modelData.getRoot();
        Map<String, ModelPartData> bones = new HashMap<>();
        Map<String, float[]> boneJoints = new HashMap<>();
        JsonArray cubes = definition.getAsJsonArray("cubes");

        // The source format stores the joint on every cube. The first cube
        // defines the parent bone origin, matching the original model builder.
        for (JsonElement cubeElement : cubes) {
            JsonObject cube = cubeElement.getAsJsonObject();
            String boneName = cube.get("bone").getAsString();
            if (!boneJoints.containsKey(boneName)) {
                boneJoints.put(boneName, vector(cube, "joint", new float[] {0, 0, 0}));
            }
        }
        for (Map.Entry<String, float[]> entry : boneJoints.entrySet()) {
            float[] joint = entry.getValue();
            bones.put(entry.getKey(), root.addChild(entry.getKey(), ModelPartBuilder.create(),
                ModelTransform.pivot(joint[0], joint[1], joint[2])));
        }

        int cubeIndex = 0;
        for (JsonElement cubeElement : cubes) {
            JsonObject cube = cubeElement.getAsJsonObject();
            String boneName = cube.get("bone").getAsString();
            ModelPartData bone = bones.get(boneName);
            if (bone == null) continue;

            float[] box = array(cube, "box", new float[] {0, 0, 0, 1, 1, 1});
            float[] uv = cube.has("uv") && !cube.get("uv").isJsonNull()
                ? array(cube, "uv", new float[] {0, 0})
                : new float[] {(cube.has("material") ? cube.get("material").getAsInt() : 0) % 4 * 128, 0};
            float[] pivot = vector(cube, "pivot", new float[] {0, 0, 0});
            float[] rotation = vector(cube, "rotation", new float[] {0, 0, 0});
            float[] scale = vector(cube, "scale", new float[] {1, 1, 1});
            float[] grow = vector(cube, "grow", new float[] {0, 0, 0});

            float x = box[0] * scale[0];
            float y = box[1] * scale[1];
            float z = box[2] * scale[2];
            float width = box[3] * scale[0];
            float height = box[4] * scale[1];
            float depth = box[5] * scale[2];

            ModelPartBuilder builder = ModelPartBuilder.create();
            if (cube.has("mirror") && cube.get("mirror").getAsBoolean()) builder.mirrored();
            builder.uv((int) uv[0], (int) uv[1]).cuboid(
                x, y, z, width, height, depth,
                new Dilation(grow[0] * scale[0], grow[1] * scale[1], grow[2] * scale[2]));

            String childName = cube.has("name") ? cube.get("name").getAsString() : "cube_" + cubeIndex;
            bone.addChild(childName + "_" + cubeIndex, builder,
                ModelTransform.of(pivot[0], pivot[1], pivot[2],
                    rotation[0], rotation[1], rotation[2]));
            cubeIndex++;
        }

        // PlayerEntityModel accesses these vanilla parts even when the source
        // avatar does not define player-style clothing or cape geometry.
        addIfMissing(root, "head");
        addIfMissing(root, "body");
        addIfMissing(root, "right_arm");
        addIfMissing(root, "left_arm");
        addIfMissing(root, "right_leg");
        addIfMissing(root, "left_leg");
        addIfMissing(root, "hat");
        addIfMissing(root, "jacket");
        addIfMissing(root, "right_sleeve");
        addIfMissing(root, "left_sleeve");
        addIfMissing(root, "right_pants");
        addIfMissing(root, "left_pants");
        addIfMissing(root, "ear");
        addIfMissing(root, "cloak");

        return new PlayerEntityModel<>(TexturedModelData.of(modelData, textureWidth, textureHeight)
            .createModel(), false);
    }

    private static void addIfMissing(ModelPartData root, String name) {
        root.addChild(name, ModelPartBuilder.create(), ModelTransform.NONE);
    }

    private static float[] array(JsonObject object, String key, float[] fallback) {
        if (!object.has(key) || object.get(key).isJsonNull()) return fallback;
        JsonArray values = object.getAsJsonArray(key);
        float[] result = new float[values.size()];
        for (int i = 0; i < values.size(); i++) result[i] = values.get(i).getAsFloat();
        return result;
    }

    private static float[] vector(JsonObject object, String key, float[] fallback) {
        float[] result = array(object, key, fallback);
        return result.length >= 3 ? result : fallback;
    }
}
