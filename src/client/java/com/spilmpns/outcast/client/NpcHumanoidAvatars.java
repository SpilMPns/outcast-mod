package com.spilmpns.outcast.client;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;

/**
 * Humanoid OUTCAST avatars. Geometry and UVs are deliberately authored per
 * mob family: the original mob texture is sampled at its native UV regions.
 * This avoids stretching an entire mob texture over the Steve skin layout.
 */
public final class NpcHumanoidAvatars {
    public enum Kind { ZOMBIE, SKELETON, ENDERMAN, PIGLIN, VILLAGER, CREEPER, FALLBACK }

    private NpcHumanoidAvatars() {}

    public static Kind kindForTranslationKey(String key) {
        // Horse variants have dedicated quadruped textures, not humanoid mob skins.
        // Keep them on the neutral fallback rather than assigning zombie/skeleton art.
        if (key.contains("horse")) return Kind.FALLBACK;
        if (key.contains("enderman")) return Kind.ENDERMAN;
        if (key.contains("skeleton") || key.contains("stray") || key.contains("bogged")) return Kind.SKELETON;
        // Test piglins before zombies: "zombified_piglin" contains both words.
        if (key.contains("piglin")) return Kind.PIGLIN;
        if (key.contains("zombie") || key.contains("husk") || key.contains("drowned")) return Kind.ZOMBIE;
        if (key.contains("villager") || key.contains("wandering_trader")) return Kind.VILLAGER;
        if (key.contains("creeper")) return Kind.CREEPER;
        return Kind.FALLBACK;
    }

    public static Identifier textureFor(Kind kind, String key) {
        String path = switch (kind) {
            case ZOMBIE -> key.contains("zombie_villager") ? "textures/entity/zombie_villager/zombie_villager.png"
                : key.contains("husk") ? "textures/entity/zombie/husk.png"
                : key.contains("drowned") ? "textures/entity/zombie/drowned.png"
                : "textures/entity/zombie/zombie.png";
            case SKELETON -> key.contains("stray") ? "textures/entity/skeleton/stray.png"
                : key.contains("bogged") ? "textures/entity/skeleton/bogged.png"
                : key.contains("wither") ? "textures/entity/skeleton/wither_skeleton.png"
                : "textures/entity/skeleton/skeleton.png";
            case ENDERMAN -> "textures/entity/enderman/enderman.png";
            case PIGLIN -> key.contains("brute") ? "textures/entity/piglin/piglin_brute.png"
                : key.contains("zombified") ? "textures/entity/piglin/zombified_piglin.png"
                : "textures/entity/piglin/piglin.png";
            case VILLAGER -> "textures/entity/villager/villager.png";
            case CREEPER -> "textures/entity/creeper/creeper.png";
            case FALLBACK -> null;
        };
        return path == null ? NpcSkinTextures.forTranslationKey(key) : Identifier.ofVanilla(path);
    }

    public static <T extends LivingEntity> PlayerEntityModel<T> createModel(Kind kind) {
        if (kind == Kind.FALLBACK) return null;
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        int width = kind == Kind.SKELETON || kind == Kind.ENDERMAN || kind == Kind.CREEPER ? 64 : 64;
        int height = kind == Kind.SKELETON || kind == Kind.ENDERMAN || kind == Kind.CREEPER ? 32 : 64;

        ModelPartData head = root.addChild("head", ModelPartBuilder.create(), ModelTransform.NONE);
        ModelPartData body = root.addChild("body", ModelPartBuilder.create(), ModelTransform.NONE);
        ModelPartData rightArm = root.addChild("right_arm", ModelPartBuilder.create(), ModelTransform.pivot(-5, 2, 0));
        ModelPartData leftArm = root.addChild("left_arm", ModelPartBuilder.create(), ModelTransform.pivot(5, 2, 0));
        ModelPartData rightLeg = root.addChild("right_leg", ModelPartBuilder.create(), ModelTransform.pivot(-2, 12, 0));
        ModelPartData leftLeg = root.addChild("left_leg", ModelPartBuilder.create(), ModelTransform.pivot(2, 12, 0));

        if (kind == Kind.ZOMBIE) {
            cube(head, "head", 0, 0, -4, -8, -4, 8, 8, 8);
            cube(body, "body", 16, 16, -4, 0, -2, 8, 12, 4);
            cube(rightArm, "right_arm", 40, 16, -4, -2, -2, 4, 12, 4);
            cube(leftArm, "left_arm", 40, 16, -4, -2, -2, 4, 12, 4);
            cube(rightLeg, "right_leg", 0, 16, -2, 0, -2, 4, 12, 4);
            cube(leftLeg, "left_leg", 0, 16, -2, 0, -2, 4, 12, 4);
        } else if (kind == Kind.SKELETON) {
            cube(head, "head", 0, 0, -4, -8, -4, 8, 8, 8);
            cube(body, "body", 16, 16, -4, 0, -2, 8, 12, 4);
            cube(rightArm, "right_arm", 40, 16, -1, -2, -1, 2, 12, 2);
            cube(leftArm, "left_arm", 40, 16, -1, -2, -1, 2, 12, 2);
            cube(rightLeg, "right_leg", 0, 16, -1, 0, -1, 2, 12, 2);
            cube(leftLeg, "left_leg", 0, 16, -1, 0, -1, 2, 12, 2);
        } else if (kind == Kind.ENDERMAN) {
            cube(head, "head", 0, 0, -4, -8, -4, 8, 8, 8);
            cube(body, "body", 32, 16, -4, 0, -2, 8, 12, 4);
            cube(rightArm, "right_arm", 56, 0, -1, -2, -1, 2, 30, 2);
            cube(leftArm, "left_arm", 56, 0, -1, -2, -1, 2, 30, 2);
            cube(rightLeg, "right_leg", 56, 0, -1, 0, -1, 2, 30, 2);
            cube(leftLeg, "left_leg", 56, 0, -1, 0, -1, 2, 30, 2);
        } else if (kind == Kind.PIGLIN) {
            cube(head, "head", 0, 0, -5, -8, -4, 10, 8, 8);
            cube(head, "snout", 31, 1, -2, -4, -5, 4, 4, 1);
            cube(head, "ear_r", 39, 6, -1, 0, -2, 1, 5, 4);
            cube(head, "ear_l", 51, 6, 0, 0, -2, 1, 5, 4);
            cube(body, "body", 16, 16, -4, 0, -2, 8, 12, 4);
            cube(rightArm, "right_arm", 40, 16, -3, -2, -2, 4, 12, 4);
            cube(leftArm, "left_arm", 32, 48, -1, -2, -2, 4, 12, 4);
            cube(rightLeg, "right_leg", 0, 16, -2, 0, -2, 4, 12, 4);
            cube(leftLeg, "left_leg", 16, 48, -2, 0, -2, 4, 12, 4);
        } else if (kind == Kind.VILLAGER) {
            cube(head, "head", 0, 0, -4, -10, -4, 8, 10, 8);
            cube(head, "nose", 24, 0, -1, -1, -6, 2, 4, 2);
            cube(body, "robe", 0, 38, -4, 0, -3, 8, 20, 6);
            cube(rightArm, "right_arm", 44, 22, -8, -2, -2, 4, 8, 4);
            cube(leftArm, "left_arm", 44, 22, 4, -2, -2, 4, 8, 4);
            cube(rightLeg, "right_leg", 0, 22, -2, 0, -2, 4, 12, 4);
            cube(leftLeg, "left_leg", 0, 22, -2, 0, -2, 4, 12, 4);
        } else { // Creeper: humanoid head and torso, four short legs attached to the torso.
            cube(head, "head", 0, 0, -4, -8, -4, 8, 8, 8);
            cube(body, "torso", 16, 16, -4, 0, -2, 8, 12, 4);
            cube(body, "front_r", 0, 16, -2, 0, -2, 4, 6, 4, -2, 18, -4);
            cube(body, "back_r", 0, 16, -2, 0, -2, 4, 6, 4, -2, 18, 4);
            cube(body, "front_l", 0, 16, -2, 0, -2, 4, 6, 4, 2, 18, -4);
            cube(body, "back_l", 0, 16, -2, 0, -2, 4, 6, 4, 2, 18, 4);
        }

        // PlayerEntityModel requires these overlay parts even when they are empty.
        root.addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("jacket", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_sleeve", ModelPartBuilder.create(), ModelTransform.pivot(-5, 2, 0));
        root.addChild("left_sleeve", ModelPartBuilder.create(), ModelTransform.pivot(5, 2, 0));
        root.addChild("right_pants", ModelPartBuilder.create(), ModelTransform.pivot(-2, 12, 0));
        root.addChild("left_pants", ModelPartBuilder.create(), ModelTransform.pivot(2, 12, 0));
        // PlayerEntityModel also requires these vanilla root parts.
        root.addChild("ear", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("cloak", ModelPartBuilder.create(), ModelTransform.NONE);
        return new PlayerEntityModel<>(TexturedModelData.of(data, width, height).createModel(), false);
    }

    private static void cube(ModelPartData parent, String name, int u, int v,
                             float x, float y, float z, float w, float h, float d) {
        cube(parent, name, u, v, x, y, z, w, h, d, 0, 0, 0);
    }

    private static void cube(ModelPartData parent, String name, int u, int v,
                             float x, float y, float z, float w, float h, float d,
                             float pivotX, float pivotY, float pivotZ) {
        parent.addChild(name, ModelPartBuilder.create().uv(u, v)
            .cuboid(x, y, z, w, h, d),
            ModelTransform.pivot(pivotX, pivotY, pivotZ));
    }
}
