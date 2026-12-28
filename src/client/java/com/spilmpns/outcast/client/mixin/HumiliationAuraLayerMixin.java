package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.render.HumiliationAuraFeature;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(LivingEntityRenderer.class)
public abstract class HumiliationAuraLayerMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow @Final protected List<FeatureRenderer<T, M>> features;

    @Inject(method = "<init>", at = @At("TAIL"))
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void outcast$addHumiliationAura(EntityRendererFactory.Context context, M model,
                                             float shadowRadius, CallbackInfo ci) {
        if ((Object) this instanceof PlayerEntityRenderer) {
            FeatureRenderer<T, M> aura = (FeatureRenderer<T, M>) (FeatureRenderer<?, ?>)
                new HumiliationAuraFeature((FeatureRendererContext<AbstractClientPlayerEntity,
                    PlayerEntityModel<AbstractClientPlayerEntity>>) (FeatureRendererContext) this);
            this.features.add(aura);
        }
    }
}
