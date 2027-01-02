package com.spilmpns.outcast.client;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;

/**
 * Phone-shaped rooftop duel fighters. The handset is the torso, not a
 * Steve head: the screen, chassis, camera island and controls are distinct
 * cuboids. Limbs are attached directly to the handset body.
 */
public final class PhoneDuelModels {
    private static final String IPHONE_NAME = "iPhone 17";
    private static final String SAMSUNG_NAME =
        "Samsung Galaxy S7 Edge Olympic Games Limited Edition";

    private PhoneDuelModels() {}

    public static boolean isPhoneFighter(MobEntity mob) {
        if (!mob.hasCustomName()) return false;
        String name = mob.getCustomName().getString();
        return IPHONE_NAME.equals(name) || SAMSUNG_NAME.equals(name);
    }

    public static boolean isIphone(MobEntity mob) {
        return mob.hasCustomName() && IPHONE_NAME.equals(mob.getCustomName().getString());
    }

    public static Identifier textureFor(MobEntity mob) {
        return Identifier.of("outcast", isIphone(mob)
            ? "textures/entity/phone_iphone.png"
            : "textures/entity/phone_samsung.png");
    }

    public static <T extends LivingEntity> PlayerEntityModel<T> createModel(boolean iphone) {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        // Keep the entire handset chassis and all surface details on the BODY part.
        // Previously the chassis lived on "head" while the screen lived on "body".
        // Mob look-at animation rotates the head independently, separating the phone
        // shell from its screen and from the limbs.
        float width = iphone ? 8.0F : 9.0F;
        float depth = iphone ? 2.0F : 2.5F;
        ModelPartBuilder handset = ModelPartBuilder.create()
            .uv(0, 0).cuboid(-width / 2.0F, -7.0F, -depth / 2.0F,
                width, 14.0F, depth)
            // Front glass is slightly proud of the chassis, with a visible bezel.
            .uv(0, 32).cuboid(-width / 2.0F + 0.65F, -5.9F,
                -depth / 2.0F - 0.18F, width - 1.3F, 11.8F, 0.24F);

        // Camera island and lenses are placed on the rear face of the same body.
        handset = handset.uv(36, 0)
            .cuboid(iphone ? -3.1F : -2.7F, -6.0F,
                depth / 2.0F + 0.08F, iphone ? 3.2F : 2.7F, 3.0F, 0.35F);
        if (iphone) {
            handset = handset.uv(48, 0)
                .cuboid(-2.8F, -5.7F, depth / 2.0F + 0.45F, 1.0F, 1.0F, 0.18F)
                .cuboid(-1.5F, -5.7F, depth / 2.0F + 0.45F, 1.0F, 1.0F, 0.18F);
        } else {
            handset = handset.uv(48, 0)
                .cuboid(-2.1F, -5.5F, depth / 2.0F + 0.45F, 1.2F, 1.2F, 0.18F);
        }

        // Side buttons are fused into the handset part so they cannot drift
        // independently when the NPC looks around or performs an attack.
        handset = handset.uv(40, 12)
            .cuboid(-width / 2.0F - 0.22F, -3.4F,
                -0.55F, 0.42F, 1.8F, 0.75F)
            .uv(44, 12)
            .cuboid(-width / 2.0F - 0.22F, -0.8F,
                -0.55F, 0.42F, 2.3F, 0.75F);
        if (!iphone) {
            handset = handset.uv(48, 12).cuboid(width / 2.0F - 0.20F, -2.2F,
                -0.55F, 0.42F, 2.8F, 0.75F);
        }

        // The phone shell belongs to the torso, not the independently animated head.
        root.addChild("head", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("body", handset, ModelTransform.NONE);

        // Arms attach at the phone's middle, legs meet the lower chassis.
        root.addChild("right_arm", ModelPartBuilder.create()
            .uv(0, 16).cuboid(-1.2F, -0.2F, -1.2F, 2.4F, 5.8F, 2.4F)
            .uv(12, 16).cuboid(-1.4F, 5.0F, -1.35F, 2.8F, 1.2F, 2.7F),
            ModelTransform.pivot(-3.9F, 3.8F, 0.0F));
        root.addChild("left_arm", ModelPartBuilder.create()
            .uv(0, 16).cuboid(-1.2F, -0.2F, -1.2F, 2.4F, 5.8F, 2.4F)
            .uv(12, 16).cuboid(-1.4F, 5.0F, -1.35F, 2.8F, 1.2F, 2.7F),
            ModelTransform.pivot(3.9F, 3.8F, 0.0F));

        root.addChild("right_leg", ModelPartBuilder.create()
            .uv(20, 16).cuboid(-1.25F, -0.35F, -1.2F, 2.5F, 5.35F, 2.4F),
            ModelTransform.pivot(-1.9F, 7.0F, 0.0F));
        root.addChild("left_leg", ModelPartBuilder.create()
            .uv(20, 16).cuboid(-1.25F, -0.35F, -1.2F, 2.5F, 5.35F, 2.4F),
            ModelTransform.pivot(1.9F, 7.0F, 0.0F));

        // Required player-model overlay parts; kept empty to avoid Steve clothing.
        root.addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);
        // PlayerEntityModel in 1.21.1 requires the vanilla ear part even when
        // the model is not wearing the default player skin. Omitting it throws
        // NoSuchElementException during entity rendering and crashes the client.
        root.addChild("ear", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_sleeve", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("left_sleeve", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_pants", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("left_pants", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("cloak", ModelPartBuilder.create(), ModelTransform.NONE);

        return new PlayerEntityModel<>(
            TexturedModelData.of(data, 64, 64).createModel(), false);
    }
}
