package com.spilmpns.outcast.client.mixin;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.client.render.entity.model.EntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface HumiliationFeatureAccessor<T extends Entity, M extends EntityModel<T>> {
    @Invoker("addFeature")
    boolean outcast$addFeature(FeatureRenderer<T, M> feature);
}
