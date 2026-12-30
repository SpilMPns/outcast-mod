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

        // Main handset: a tall, compact phone body centered around the origin.
        float width = iphone ? 8.0F : 9.0F;
        float depth = iphone ? 2.0F : 2.5F;
        root.addChild("head", ModelPartBuilder.create()
            .uv(0, 0).cuboid(-width / 2.0F, -7.0F, -depth / 2.0F,
                width, 14.0F, depth),
            ModelTransform.NONE);

        // Raised screen glass and bezel sit on the front face.
        root.addChild("body", ModelPartBuilder.create()
            .uv(0, 32).cuboid(-width / 2.0F + 0.65F, -5.9F,
                -depth / 2.0F - 0.16F, width - 1.3F, 11.8F, 0.22F),
            ModelTransform.NONE);

        // Distinct camera island on the back; position differs by handset.
        ModelPartBuilder rear = ModelPartBuilder.create()
            .uv(36, 0).cuboid(iphone ? -3.1F : -2.7F, -6.0F,
                depth / 2.0F + 0.08F, iphone ? 3.2F : 2.7F, 3.0F, 0.35F);
        if (iphone) {
            rear = rear.uv(48, 0)
                .cuboid(-2.8F, -5.7F, depth / 2.0F + 0.45F, 1.0F, 1.0F, 0.18F)
                .cuboid(-1.5F, -5.7F, depth / 2.0F + 0.45F, 1.0F, 1.0F, 0.18F);
        } else {
            rear = rear.uv(48, 0)
                .cuboid(-2.1F, -5.5F, depth / 2.0F + 0.45F, 1.2F, 1.2F, 0.18F);
        }
        root.addChild("ear", rear, ModelTransform.NONE);

        // Side controls are separate geometry, not painted-on pixels.
        ModelPartBuilder controls = ModelPartBuilder.create()
            .uv(40, 12).cuboid(-width / 2.0F - 0.22F, -3.4F,
                -0.55F, 0.42F, 1.8F, 0.75F)
            .uv(44, 12).cuboid(-width / 2.0F - 0.22F, -0.8F,
                -0.55F, 0.42F, 2.3F, 0.75F);
        if (!iphone) {
            controls = controls.uv(48, 12).cuboid(width / 2.0F - 0.20F, -2.2F,
                -0.55F, 0.42F, 2.8F, 0.75F);
        }
        root.addChild("jacket", controls, ModelTransform.NONE);

        // Arms attach at the phone's middle, legs meet the lower chassis.
        root.addChild("right_arm", ModelPartBuilder.create()
            .uv(0, 16).cuboid(-1.15F, 0.0F, -1.15F, 2.3F, 5.8F, 2.3F)
            .uv(12, 16).cuboid(-1.35F, 5.2F, -1.3F, 2.7F, 1.1F, 2.7F),
            ModelTransform.pivot(-width / 2.0F - 0.9F, -1.0F, 0.0F));
        root.addChild("left_arm", ModelPartBuilder.create()
            .uv(0, 16).cuboid(-1.15F, 0.0F, -1.15F, 2.3F, 5.8F, 2.3F)
            .uv(12, 16).cuboid(-1.35F, 5.2F, -1.3F, 2.7F, 1.1F, 2.7F),
            ModelTransform.pivot(width / 2.0F + 0.9F, -1.0F, 0.0F));

        root.addChild("right_leg", ModelPartBuilder.create()
            .uv(20, 16).cuboid(-1.15F, 0.0F, -1.15F, 2.3F, 5.0F, 2.3F),
            ModelTransform.pivot(-2.0F, 6.7F, 0.0F));
        root.addChild("left_leg", ModelPartBuilder.create()
            .uv(20, 16).cuboid(-1.15F, 0.0F, -1.15F, 2.3F, 5.0F, 2.3F),
            ModelTransform.pivot(2.0F, 6.7F, 0.0F));

        // Required player-model overlay parts; kept empty to avoid Steve clothing.
        root.addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_sleeve", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("left_sleeve", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_pants", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("left_pants", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("cloak", ModelPartBuilder.create(), ModelTransform.NONE);

        return new PlayerEntityModel<>(
            TexturedModelData.of(data, 64, 64).createModel(), false);
    }
}
