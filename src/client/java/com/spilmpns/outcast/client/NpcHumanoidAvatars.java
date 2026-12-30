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


    /**
     * Dedicated geometry for named school characters. Each NPC gets its own model
     * instance with character-specific silhouette details rather than a villager mesh.
     */
    public static <T extends LivingEntity> PlayerEntityModel<T> createSchoolModel(String name, boolean slimArms) {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        ModelPartData head = root.addChild("head", ModelPartBuilder.create(), ModelTransform.NONE);
        ModelPartData body = root.addChild("body", ModelPartBuilder.create(), ModelTransform.NONE);
        ModelPartData rightArm = root.addChild("right_arm", ModelPartBuilder.create(), ModelTransform.pivot(-5, 2, 0));
        ModelPartData leftArm = root.addChild("left_arm", ModelPartBuilder.create(), ModelTransform.pivot(5, 2, 0));
        ModelPartData rightLeg = root.addChild("right_leg", ModelPartBuilder.create(), ModelTransform.pivot(-2, 12, 0));
        ModelPartData leftLeg = root.addChild("left_leg", ModelPartBuilder.create(), ModelTransform.pivot(2, 12, 0));

        float headWidth = name.equals("Дядька") ? 8.5F : 8.0F;
        float headHeight = name.equals("Дядька") ? 9.0F : 8.0F;
        float bodyHeight = name.equals("Дядька") ? 13.0F : name.equals("Учительница Елена") ? 12.0F : 11.0F;
        cube(head, "head", 0, 0, -headWidth / 2, -8, -4, headWidth, headHeight, 8);
        // Always provide a complete torso mesh underneath each character's outfit.
        // Without this base cuboid, an outfit UV/mesh mismatch can leave the head
        // and limbs visually detached from the body.
        cube(body, "school_body_base", 16, 16, -4, 0, -2, 8, bodyHeight, 4);

        // Populate the complete player mesh so NPCs never render as detached heads.
        // Populate the complete player mesh so NPCs never render as detached heads.
        if (name.equals("Дядька")) {
            cube(body, "uncle_cloak_body", 0, 38, -5, 0, -3, 10, 13, 6);
            cube(rightArm, "uncle_cloak_right", 0, 38, -4, -2, -2, 4, 13, 4);
            cube(leftArm, "uncle_cloak_left", 0, 38, -4, -2, -2, 4, 13, 4);
        } else {
            float armWidth = slimArms ? 3.0F : 4.0F;
            float armX = slimArms ? -1.5F : -2.0F;
            cube(rightArm, "school_right_arm", 40, 16, armX, -2, -2, armWidth, 12, 4);
            cube(leftArm, "school_left_arm", 32, 48, armX, -2, -2, armWidth, 12, 4);
        }
        cube(rightLeg, "right_leg", 0, 16, -2, 0, -2, 4, 12, 4);
        cube(leftLeg, "left_leg", 16, 48, -2, 0, -2, 4, 12, 4);

        if (name.equals("Дядька")) {
            // Wide brim and tall crown are part of the actual head geometry.
            cube(head, "hat_brim", 0, 38, -5, -9, -4, 10, 1, 8);
            cube(head, "hat_crown", 0, 38, -3.5F, -13, -3, 7, 4, 6);
            cube(head, "glasses_left", 0, 38, -3.5F, -5, -4.25F, 3, 2, 0.5F);
            cube(head, "glasses_right", 0, 38, 0.5F, -5, -4.25F, 3, 2, 0.5F);
        } else if (name.equals("Задира Боб")) {
            cube(head, "bob_hair_top", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "bob_hair_back", 32, 0, -4.5F, -7, 3.5F, 9, 4, 1);
            cube(head, "bob_fringe", 32, 0, -3.5F, -7, -4.1F, 7, 2, 1);
        } else if (name.equals("Учительница Елена")) {
            cube(head, "elena_bun", 32, 0, -1.5F, -10, 2.5F, 3, 3, 3);
            cube(head, "elena_side_hair", 32, 0, -4.5F, -7, -3.5F, 1, 6, 7);
            cube(head, "elena_fringe", 32, 0, -3.5F, -8, -4.1F, 7, 2, 1);
        } else if (name.equals("Анна Волкова")) {
            cube(head, "anna_ponytail", 32, 0, -1.5F, -5, 3.5F, 3, 5, 3);
            cube(head, "anna_fringe", 32, 0, -4.5F, -8, -4.1F, 9, 2, 1);
            cube(head, "anna_side_lock", 32, 0, 3.5F, -6, -3.5F, 1, 5, 7);
        } else if (name.equals("София Белова")) {
            cube(head, "sofia_bob_top", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "sofia_left_bob", 32, 0, -4.5F, -7, -3.5F, 1, 7, 7);
            cube(head, "sofia_right_bob", 32, 0, 3.5F, -7, -3.5F, 1, 7, 7);
        } else if (name.equals("Ева Миронова")) {
            cube(head, "eva_long_hair", 32, 0, -4.5F, -7, 2.5F, 9, 8, 2);
            cube(head, "eva_left_lock", 32, 0, -4.5F, -6, -3.5F, 1, 7, 7);
            cube(head, "eva_right_lock", 32, 0, 3.5F, -6, -3.5F, 1, 7, 7);
        } else if (name.equals("Мария Лебедева")) {
            cube(head, "maria_top", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "maria_braid", 32, 0, 3.5F, -5, 2.5F, 2, 8, 2);
            cube(head, "maria_left_lock", 32, 0, -4.5F, -6, -3.5F, 1, 6, 7);
        } else if (name.equals("Алиса Павлова")) {
            cube(head, "alisa_top", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "alisa_side_braid", 32, 0, -5.0F, -3, 0.5F, 2, 7, 2);
            cube(head, "alisa_fringe", 32, 0, -4.5F, -7, -4.1F, 9, 2, 1);
        } else if (name.equals("Вера Смирнова")) {
            cube(head, "vera_top", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "vera_bun_left", 32, 0, -5.0F, -6, 1.5F, 3, 3, 3);
            cube(head, "vera_bun_right", 32, 0, 2.0F, -6, 1.5F, 3, 3, 3);
        } else if (name.equals("Максим Орлов")) {
            cube(head, "maksim_short_hair", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "maksim_sideburns", 32, 0, -4.5F, -6, -3.5F, 1, 3, 7);
        } else if (name.equals("Даниил Крылов")) {
            cube(head, "daniil_spikes", 32, 0, -4.5F, -10, -3.5F, 9, 3, 7);
            cube(head, "daniil_back", 32, 0, -4.5F, -7, 3.5F, 9, 3, 1);
        } else if (name.equals("Илья Соколов")) {
            cube(head, "ilya_swept_hair", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "ilya_fringe", 32, 0, -4.5F, -7, -4.1F, 5, 2, 1);
        } else if (name.equals("Артём Фомин")) {
            cube(head, "artem_curl_top", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "artem_curl_front", 32, 0, -2.5F, -8, -4.2F, 5, 2, 1);
            cube(head, "artem_back", 32, 0, -4.5F, -7, 3.5F, 9, 3, 1);
        } else if (name.equals("Кирилл Егоров")) {
            cube(head, "kirill_quiff", 32, 0, -4.5F, -10, -3.5F, 9, 3, 7);
            cube(head, "kirill_back", 32, 0, -4.5F, -7, 3.5F, 9, 3, 1);
        } else if (name.equals("Никита Жуков")) {
            cube(head, "nikita_top", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
            cube(head, "nikita_fringe", 32, 0, -4.5F, -7, -4.1F, 9, 3, 1);
        } else {
            cube(head, "default_hair", 32, 0, -4.5F, -9, -3.5F, 9, 2, 7);
        }

        // Individual outfit silhouettes: these are separate authored meshes,
        // not just recolours of the same Steve-shaped body. Every addition is
        // attached to the torso or limb pivot so no part floats away while animating.
        switch (name) {
            case "Анна Волкова" -> {
                cube(body, "anna_cardigan", 16, 16, -4.5F, 1, -2.6F, 9, 10, 5);
                cube(body, "anna_collar_left", 0, 38, -3.5F, 0, -3.0F, 3, 3, 1);
                cube(body, "anna_collar_right", 0, 38, 0.5F, 0, -3.0F, 3, 3, 1);
            }
            case "Максим Орлов" -> {
                cube(body, "maksim_hoodie", 16, 16, -4.8F, 0, -2.8F, 9.6F, 12, 5.6F);
                cube(body, "maksim_hood", 32, 0, -4.8F, -1, 1.5F, 9.6F, 4, 2.5F);
                cube(body, "maksim_pocket", 16, 16, -2, 7, -3.1F, 4, 3, 0.6F);
            }
            case "София Белова" -> {
                cube(body, "sofia_sweater", 16, 16, -4.6F, 1, -2.6F, 9.2F, 10, 5.2F);
                cube(body, "sofia_scarf", 0, 38, -4.7F, 0, -3.1F, 9.4F, 2, 0.8F);
                cube(body, "sofia_skirt_front", 16, 48, -4.5F, 9, -2.7F, 9, 3, 5.4F);
            }
            case "Даниил Крылов" -> {
                cube(body, "daniil_jacket", 16, 16, -4.7F, 0, -2.7F, 9.4F, 12, 5.4F);
                cube(body, "daniil_zipper", 0, 38, -0.3F, 1, -3.0F, 0.6F, 10, 0.5F);
                cube(rightArm, "daniil_right_cuff", 40, 16, -2.2F, 8, -2.2F, 4.4F, 2, 4.4F);
                cube(leftArm, "daniil_left_cuff", 32, 48, -2.2F, 8, -2.2F, 4.4F, 2, 4.4F);
            }
            case "Ева Миронова" -> {
                cube(body, "eva_long_coat", 16, 16, -4.7F, 0, -2.7F, 9.4F, 12, 5.4F);
                cube(body, "eva_belt", 0, 38, -4.8F, 7, -3.0F, 9.6F, 1.2F, 0.6F);
                cube(body, "eva_coat_hem", 16, 48, -4.9F, 10, -2.9F, 9.8F, 2, 5.8F);
            }
            case "Илья Соколов" -> {
                cube(body, "ilya_sport_jacket", 16, 16, -4.6F, 0, -2.6F, 9.2F, 12, 5.2F);
                cube(body, "ilya_shoulder_stripe", 0, 38, -4.8F, 1, -3.0F, 9.6F, 1.5F, 0.7F);
                cube(rightLeg, "ilya_right_trouser_stripe", 0, 16, -2.2F, 1, -2.2F, 0.6F, 9, 4.4F);
            }
            case "Мария Лебедева" -> {
                cube(body, "maria_dress", 16, 16, -4.8F, 0, -2.8F, 9.6F, 12, 5.6F);
                cube(body, "maria_dress_hem", 16, 48, -5.0F, 9, -3.0F, 10, 3, 6);
                cube(body, "maria_bow", 0, 38, -1.5F, -1, -3.3F, 3, 2, 1);
            }
            case "Артём Фомин" -> {
                cube(body, "artem_vest", 16, 16, -4.5F, 0, -2.5F, 9, 12, 5);
                cube(body, "artem_shoulder_left", 0, 38, 0.5F, -0.5F, -2.8F, 4, 2, 5.6F);
                cube(body, "artem_shoulder_right", 0, 38, -4.5F, -0.5F, -2.8F, 4, 2, 5.6F);
            }
            case "Кирилл Егоров" -> {
                cube(body, "kirill_puffer", 16, 16, -5.0F, 0, -3.0F, 10, 12, 6);
                cube(body, "kirill_high_collar", 0, 38, -4.8F, -1, -3.2F, 9.6F, 3, 6.4F);
            }
            case "Алиса Павлова" -> {
                cube(body, "alisa_tunic", 16, 16, -4.7F, 0, -2.7F, 9.4F, 12, 5.4F);
                cube(body, "alisa_bow_front", 0, 38, -1.5F, 1, -3.2F, 3, 3, 0.8F);
                cube(body, "alisa_skirt", 16, 48, -4.8F, 9, -2.8F, 9.6F, 3, 5.6F);
            }
            case "Никита Жуков" -> {
                cube(body, "nikita_oversized_hoodie", 16, 16, -5.0F, -0.5F, -3.0F, 10, 13, 6);
                cube(body, "nikita_front_pocket", 16, 48, -2.5F, 7, -3.2F, 5, 3, 0.6F);
            }
            case "Вера Смирнова" -> {
                cube(body, "vera_blazer", 16, 16, -4.6F, 0, -2.6F, 9.2F, 12, 5.2F);
                cube(body, "vera_lapel_left", 0, 38, -3.5F, 0, -3.0F, 2.5F, 4, 0.7F);
                cube(body, "vera_lapel_right", 1, 38, 1.0F, 0, -3.0F, 2.5F, 4, 0.7F);
            }
            case "Задира Боб" -> {
                cube(body, "bob_bomber_jacket", 16, 16, -4.8F, 0, -2.8F, 9.6F, 12, 5.6F);
                cube(body, "bob_bomber_band", 0, 38, -4.9F, 9, -3.0F, 9.8F, 2, 6);
                cube(rightArm, "bob_right_sleeve_band", 40, 16, -2.2F, 7, -2.2F, 4.4F, 1.5F, 4.4F);
            }
            case "Учительница Елена" -> {
                cube(body, "elena_formal_jacket", 16, 16, -4.8F, 0, -2.8F, 9.6F, 12, 5.6F);
                cube(body, "elena_neck_scarf", 0, 38, -2.0F, -1, -3.2F, 4, 4, 0.8F);
                cube(body, "elena_skirt", 16, 48, -4.7F, 9, -2.7F, 9.4F, 3, 5.4F);
            }
            case "Дядька" -> {
                cube(body, "uncle_cloak_collar", 0, 38, -4.0F, -1, -3.6F, 8, 3, 1.2F);
                cube(body, "uncle_clasp", 0, 38, -0.7F, 2, -4.0F, 1.4F, 2, 0.7F);
            }
            default -> {
                cube(body, "school_uniform_outer", 16, 16, -4.5F, 0, -2.5F, 9, 12, 5);
            }
        }

        root.addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("jacket", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_sleeve", ModelPartBuilder.create(), ModelTransform.pivot(-5, 2, 0));
        root.addChild("left_sleeve", ModelPartBuilder.create(), ModelTransform.pivot(5, 2, 0));
        root.addChild("right_pants", ModelPartBuilder.create(), ModelTransform.pivot(-2, 12, 0));
        root.addChild("left_pants", ModelPartBuilder.create(), ModelTransform.pivot(2, 12, 0));
        root.addChild("ear", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("cloak", ModelPartBuilder.create(), ModelTransform.NONE);
        return new PlayerEntityModel<>(TexturedModelData.of(data, 64, 64).createModel(), slimArms);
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
