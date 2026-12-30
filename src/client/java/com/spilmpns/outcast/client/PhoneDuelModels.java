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
 * Purpose-built humanoid phone fighters used by the rooftop duel.
 * The phone itself is the large rectangular head; the smaller torso,
 * articulated arms and legs use separate UV regions in each 64x64 texture.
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

        // The large phone-shaped head is the fighter's main body and face.
        // iPhone 17 is slightly narrower; the Galaxy model keeps a wider body.
        float phoneWidth = iphone ? 9.0F : 10.0F;
        root.addChild("head", ModelPartBuilder.create()
            .uv(0, 0).cuboid(-phoneWidth / 2.0F, -8.0F, -1.0F, phoneWidth, 12.0F, 2.0F),
            ModelTransform.NONE);

        // Adjacent vertical ranges deliberately meet at y=4 and y=12.
        // This avoids the floating/disconnected body-part appearance seen in
        // earlier imported humanoid models.
        root.addChild("body", ModelPartBuilder.create()
            .uv(28, 2).cuboid(-3.0F, 4.0F, -1.0F, 6.0F, 8.0F, 2.0F),
            ModelTransform.NONE);

        root.addChild("right_arm", ModelPartBuilder.create()
            .uv(40, 2).cuboid(-1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F),
            ModelTransform.pivot(-5.0F, 4.0F, 0.0F));
        root.addChild("left_arm", ModelPartBuilder.create()
            .uv(46, 2).cuboid(-1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F),
            ModelTransform.pivot(5.0F, 4.0F, 0.0F));

        root.addChild("right_leg", ModelPartBuilder.create()
            .uv(52, 2).cuboid(-1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F),
            ModelTransform.pivot(-2.0F, 12.0F, 0.0F));
        root.addChild("left_leg", ModelPartBuilder.create()
            .uv(58, 2).cuboid(-1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F),
            ModelTransform.pivot(2.0F, 12.0F, 0.0F));

        // PlayerEntityModel expects these overlay parts to exist.
        root.addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("jacket", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("right_sleeve", ModelPartBuilder.create(),
            ModelTransform.pivot(-5.0F, 1.0F, 0.0F));
        root.addChild("left_sleeve", ModelPartBuilder.create(),
            ModelTransform.pivot(5.0F, 1.0F, 0.0F));
        root.addChild("right_pants", ModelPartBuilder.create(),
            ModelTransform.pivot(-2.0F, 12.0F, 0.0F));
        root.addChild("left_pants", ModelPartBuilder.create(),
            ModelTransform.pivot(2.0F, 12.0F, 0.0F));
        root.addChild("ear", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("cloak", ModelPartBuilder.create(), ModelTransform.NONE);

        return new PlayerEntityModel<>(
            TexturedModelData.of(data, 64, 64).createModel(), false);
    }
}
