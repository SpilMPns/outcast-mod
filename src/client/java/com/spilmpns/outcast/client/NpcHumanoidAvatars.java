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
 * Humanoid OUTCAST avatars. Each avatar uses the original mob texture with
 * UV coordinates authored for humanoid body parts, rather than stretching a
 * complete mob texture over the Steve skin layout.
 *
 * The initial port covers the humanoid-shaped vanilla families whose native
 * textures have compatible head/body/limb regions. Non-humanoid mobs are
 * deliberately left on the existing fallback until their extra geometry is
 * ported as well.
 */
public final class NpcHumanoidAvatars {
    public enum Kind { ZOMBIE, SKELETON, ENDERMAN, FALLBACK }

    private NpcHumanoidAvatars() {}

    public static Kind kindForTranslationKey(String key) {
        if (key.contains("enderman")) return Kind.ENDERMAN;
        if (key.contains("skeleton") || key.contains("stray") || key.contains("bogged")) return Kind.SKELETON;
        if (key.contains("zombie") || key.contains("husk") || key.contains("drowned")) return Kind.ZOMBIE;
        return Kind.FALLBACK;
    }

    public static Identifier textureFor(Kind kind, String key) {
        String path = switch (kind) {
            case ZOMBIE -> key.contains("husk") ? "textures/entity/zombie/husk.png"
                : key.contains("drowned") ? "textures/entity/zombie/drowned.png"
                : "textures/entity/zombie/zombie.png";
            case SKELETON -> key.contains("stray") ? "textures/entity/skeleton/stray.png"
                : key.contains("bogged") ? "textures/entity/skeleton/bogged.png"
                : "textures/entity/skeleton/skeleton.png";
            case ENDERMAN -> "textures/entity/enderman/enderman.png";
            case FALLBACK -> null;
        };
        return path == null ? NpcSkinTextures.forTranslationKey(key) : Identifier.ofVanilla(path);
    }

    public static <T extends LivingEntity> PlayerEntityModel<T> createModel(Kind kind) {
        if (kind == Kind.FALLBACK) return null;

        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        boolean thin = kind == Kind.SKELETON;
        boolean tall = kind == Kind.ENDERMAN;
        int armUv = kind == Kind.ENDERMAN ? 56 : 40;
        int legUv = kind == Kind.ENDERMAN ? 56 : 0;
        int bodyUvU = kind == Kind.ENDERMAN ? 32 : 16;
        int bodyUvV = 16;

        root.addChild("head", ModelPartBuilder.create().uv(0, 0)
            .cuboid(-4, -8, -4, 8, 8, 8), ModelTransform.NONE);
        root.addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);

        if (tall) {
            root.addChild("body", ModelPartBuilder.create().uv(bodyUvU, bodyUvV)
                .cuboid(-4, 0, -2, 8, 11, 4), ModelTransform.NONE);
            root.addChild("right_arm", ModelPartBuilder.create().uv(armUv, 0)
                .cuboid(-1, -2, -1, 2, 17, 2), ModelTransform.pivot(-5, 2, 0));
            root.addChild("left_arm", ModelPartBuilder.create().uv(armUv, 0).mirrored()
                .cuboid(-1, -2, -1, 2, 17, 2), ModelTransform.pivot(5, 2, 0));
            root.addChild("right_leg", ModelPartBuilder.create().uv(legUv, 0)
                .cuboid(-1, 0, -1, 2, 17, 2), ModelTransform.pivot(-2, 12, 0));
            root.addChild("left_leg", ModelPartBuilder.create().uv(legUv, 0).mirrored()
                .cuboid(-1, 0, -1, 2, 17, 2), ModelTransform.pivot(2, 12, 0));
        } else {
            root.addChild("body", ModelPartBuilder.create().uv(bodyUvU, bodyUvV)
                .cuboid(-4, 0, -2, 8, 12, 4), ModelTransform.NONE);
            int limbWidth = thin ? 2 : 4;
            int limbX = -limbWidth / 2;
            root.addChild("right_arm", ModelPartBuilder.create().uv(armUv, 16)
                .cuboid(limbX, -2, -2, limbWidth, 12, thin ? 2 : 4), ModelTransform.pivot(-5, 2, 0));
            root.addChild("left_arm", ModelPartBuilder.create().uv(armUv, 16).mirrored()
                .cuboid(limbX, -2, -2, limbWidth, 12, 2), ModelTransform.pivot(5, 2, 0));
            root.addChild("right_leg", ModelPartBuilder.create().uv(legUv, 16)
                .cuboid(limbX, 0, -2, limbWidth, 12, thin ? 2 : 4), ModelTransform.pivot(-2, 12, 0));
            root.addChild("left_leg", ModelPartBuilder.create().uv(legUv, 16).mirrored()
                .cuboid(limbX, 0, -2, limbWidth, 12, 2), ModelTransform.pivot(2, 12, 0));
        }

        // Empty overlay parts are required by PlayerEntityModel's constructor.
        root.addChild("jacket", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_sleeve", ModelPartBuilder.create(), ModelTransform.pivot(-5, 2, 0));
        root.addChild("left_sleeve", ModelPartBuilder.create(), ModelTransform.pivot(5, 2, 0));
        root.addChild("right_pants", ModelPartBuilder.create(), ModelTransform.pivot(-2, 12, 0));
        root.addChild("left_pants", ModelPartBuilder.create(), ModelTransform.pivot(2, 12, 0));

        return new PlayerEntityModel<>(TexturedModelData.of(data, 64, kind == Kind.SKELETON || kind == Kind.ENDERMAN ? 32 : 64).createModel(), false);
    }
}
