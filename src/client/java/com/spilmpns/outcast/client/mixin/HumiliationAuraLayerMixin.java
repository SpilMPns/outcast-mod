package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.render.HumiliationAuraFeature;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class HumiliationAuraLayerMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void outcast$addHumiliationAura(EntityRendererFactory.Context context, boolean slim, CallbackInfo ci) {
        HumiliationFeatureAccessor accessor = (HumiliationFeatureAccessor)(Object)this;
        accessor.outcast$addFeature(new HumiliationAuraFeature(
            (FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>>)(Object)this
        ));
    }
}
