package com.spilmpns.outcast.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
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
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/** Loads the source Duel Avatar cube catalog as native Fabric client models. */
public final class DuelCatalogModelLoader {
    private static final Identifier CATALOG = Identifier.of("outcast", "duel_models.json.gz");
    private static final Map<String, JsonArray> DEFINITIONS = new HashMap<>();
    private static final Set<String> CHECKED_TEXTURES = new HashSet<>();
    private static final Set<String> INCOMPATIBLE_TEXTURES = new HashSet<>();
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
                int skippedWithoutTexture = 0;
                for (JsonElement element : entries) {
                    JsonArray definition = element.getAsJsonArray();
                    // Custom-texture models are intentionally deferred until their source
                    // textures and UV/material data are ported together.
                    if (definition.get(1).isJsonNull()) {
                        skippedWithoutTexture++;
                        continue;
                    }
                    DEFINITIONS.put(definition.get(0).getAsString(), definition);
                }
                System.out.println("[OUTCAST] Deferred " + skippedWithoutTexture
                    + " duel avatar definitions without ported textures");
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
        String id = entityId(translationKey);
        JsonArray definition = DEFINITIONS.get(id);
        return definition != null && isTextureCompatible(id, definition);
    }

    public static Identifier textureFor(String translationKey) {
        return textureFor(translationKey, null);
    }

    /**
     * Prefer the entity renderer's actual texture when it has the same UV canvas
     * dimensions as the imported model. This preserves cat, horse, fox, parrot,
     * and other vanilla texture variants instead of forcing the catalog example.
     */
    public static Identifier textureFor(String translationKey, Identifier entityTexture) {
        loadCatalog();
        String id = entityId(translationKey);
        JsonArray definition = DEFINITIONS.get(id);
        if (definition != null && isTextureCompatible(id, definition)) {
            int width = definition.get(2).getAsInt();
            int height = definition.get(3).getAsInt();
            if (entityTexture != null && hasCompatibleTexture(entityTexture, width, height)) {
                return entityTexture;
            }
            return legacyTextureAlias(Identifier.of(definition.get(1).getAsString()));
        }
        return NpcSkinTextures.forTranslationKey(translationKey);
    }

    public static <T extends LivingEntity> PlayerEntityModel<T> createModel(String translationKey) {
        loadCatalog();
        String id = entityId(translationKey);
        JsonArray definition = DEFINITIONS.get(id);
        if (definition == null || !isTextureCompatible(id, definition)) return null;

        int textureWidth = definition.get(2).getAsInt();
        int textureHeight = definition.get(3).getAsInt();
        JsonArray cubes = definition.get(4).getAsJsonArray();

        ModelData modelData = new ModelData();
        ModelPartData root = modelData.getRoot();
        Map<String, ModelPartData> bones = new HashMap<>();
        Map<String, float[]> joints = new HashMap<>();

        for (JsonElement element : cubes) {
            JsonArray cube = element.getAsJsonArray();
            String bone = cube.get(0).getAsString();
            if (!joints.containsKey(bone)) {
                JsonElement joint = cube.get(8);
                // Match the source renderer: vanilla humanoid pivots are defaults,
                // and a catalog joint overrides them only when it is actually present.
                joints.put(bone, joint == null || joint.isJsonNull()
                    ? defaultJoint(bone) : vector(joint));
            }
        }
        for (Map.Entry<String, float[]> entry : joints.entrySet()) {
            float[] joint = entry.getValue();
            bones.put(entry.getKey(), root.addChild(entry.getKey(), ModelPartBuilder.create(),
                ModelTransform.pivot(joint[0], joint[1], joint[2])));
        }

        int index = 0;
        for (JsonElement element : cubes) {
            JsonArray cube = element.getAsJsonArray();
            ModelPartData bone = bones.get(cube.get(0).getAsString());
            if (bone == null) continue;
            float[] box = vector6(cube.get(1));
            float[] uv = vector2(cube.get(2));
            // The source renderer stores each cube pivot relative to its bone.
            // The bone itself is positioned at the catalog joint above, so do not
            // subtract the joint here; doing so moves every limb away from its rig.
            float[] pivot = optionalVector(cube.get(3), new float[] {0, 0, 0});
            float[] rotation = optionalVector(cube.get(4), new float[] {0, 0, 0});
            float[] scale = optionalVector(cube.get(5), new float[] {1, 1, 1});
            float[] grow = optionalVector(cube.get(7), new float[] {0, 0, 0});

            ModelPartBuilder builder = ModelPartBuilder.create();
            // The compact source catalog stores absent mirror flags as JSON null.
            if (!cube.get(6).isJsonNull() && cube.get(6).getAsBoolean()) builder.mirrored();
            builder.uv((int) uv[0], (int) uv[1]).cuboid(
                box[0] * scale[0], box[1] * scale[1], box[2] * scale[2],
                box[3] * scale[0], box[4] * scale[1], box[5] * scale[2],
                new Dilation(grow[0], grow[1], grow[2]));
            bone.addChild("catalog_cube_" + index++, builder,
                ModelTransform.of(pivot[0], pivot[1], pivot[2],
                    rotation[0], rotation[1], rotation[2]));
        }

        for (String requiredPart : new String[] {"head", "body", "right_arm", "left_arm",
                "right_leg", "left_leg", "hat", "jacket", "right_sleeve", "left_sleeve",
                "right_pants", "left_pants", "ear", "cloak"}) {
            if (!bones.containsKey(requiredPart)) {
                root.addChild(requiredPart, ModelPartBuilder.create(), ModelTransform.NONE);
            }
        }

        return new PlayerEntityModel<>(TexturedModelData.of(modelData, textureWidth, textureHeight)
            .createModel(), false);
    }

    private static synchronized boolean isTextureCompatible(String id, JsonArray definition) {
        if (CHECKED_TEXTURES.contains(id)) return !INCOMPATIBLE_TEXTURES.contains(id);
        CHECKED_TEXTURES.add(id);
        if (hasCompatibleTexture(definition)) return true;
        INCOMPATIBLE_TEXTURES.add(id);
        System.err.println("[OUTCAST] Disabled duel model '" + id
            + "' because its texture is missing or incompatible with this Minecraft version");
        return false;
    }

    private static boolean hasCompatibleTexture(JsonArray definition) {
        Identifier texture = legacyTextureAlias(Identifier.of(definition.get(1).getAsString()));
        return hasCompatibleTexture(texture, definition.get(2).getAsInt(),
            definition.get(3).getAsInt());
    }

    private static boolean hasCompatibleTexture(Identifier texture, int expectedWidth,
                                                int expectedHeight) {
        Resource resource = MinecraftClient.getInstance().getResourceManager()
            .getResource(texture).orElse(null);
        if (resource == null) return false;

        try (var stream = resource.getInputStream();
             NativeImage image = NativeImage.read(stream)) {
            return image.getWidth() == expectedWidth && image.getHeight() == expectedHeight;
        } catch (Exception exception) {
            System.err.println("[OUTCAST] Could not validate duel texture " + texture
                + ": " + exception.getMessage());
            return false;
        }
    }

    private static Identifier legacyTextureAlias(Identifier texture) {
        String path = texture.getPath();
        // These three models come from a newer Minecraft asset layout. OUTCAST
        // targets 1.21.1, where the corresponding vanilla textures use legacy paths.
        return switch (path) {
            case "textures/entity/chicken/chicken_temperate.png" ->
                Identifier.of(texture.getNamespace(), "textures/entity/chicken.png");
            case "textures/entity/cow/cow_temperate.png" ->
                Identifier.of(texture.getNamespace(), "textures/entity/cow/cow.png");
            case "textures/entity/pig/pig_temperate.png" ->
                Identifier.of(texture.getNamespace(), "textures/entity/pig/pig.png");
            default -> texture;
        };
    }

    private static float[] defaultJoint(String bone) {
        return switch (bone) {
            case "right_arm" -> new float[] {-5, 2, 0};
            case "left_arm" -> new float[] {5, 2, 0};
            case "right_leg" -> new float[] {-1.9f, 12, 0};
            case "left_leg" -> new float[] {1.9f, 12, 0};
            default -> new float[] {0, 0, 0};
        };
    }

    private static float[] vector(JsonElement element) {
        if (element == null || element.isJsonNull()) return new float[] {0, 0, 0};
        JsonArray values = element.getAsJsonArray();
        return new float[] {values.get(0).getAsFloat(), values.get(1).getAsFloat(),
            values.get(2).getAsFloat()};
    }

    private static float[] optionalVector(JsonElement element, float[] fallback) {
        return element == null || element.isJsonNull() ? fallback : vector(element);
    }

    private static float[] vector6(JsonElement element) {
        JsonArray values = element.getAsJsonArray();
        return new float[] {values.get(0).getAsFloat(), values.get(1).getAsFloat(),
            values.get(2).getAsFloat(), values.get(3).getAsFloat(),
            values.get(4).getAsFloat(), values.get(5).getAsFloat()};
    }

    private static float[] vector2(JsonElement element) {
        if (element == null || element.isJsonNull()) return new float[] {0, 0};
        JsonArray values = element.getAsJsonArray();
        return new float[] {values.get(0).getAsFloat(), values.get(1).getAsFloat()};
    }
}
