package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.ModItems;
import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * During OUTCAST bullying, every MobEntity is rendered with a player-shaped
 * NPC model while retaining the texture returned by its original renderer.
 *
 * Entity-specific feature layers are temporarily disabled because layers such
 * as sheep wool or armor stand equipment are coupled to their original model
 * classes and cannot safely render against PlayerEntityModel.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class MobNpcRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow protected M model;
    @Shadow @Final protected List<FeatureRenderer<T, M>> features;

    @Unique private M outcast$originalModel;
    @Unique private PlayerEntityModel<T> outcast$npcModel;
    @Unique private List<FeatureRenderer<T, M>> outcast$originalFeatures;

    @Inject(method = "method_4054", remap = false, at = @At("HEAD"))
    private void outcast$useNpcModel(T entity, float yaw, float tickDelta,
                                     MatrixStack matrices,
                                     VertexConsumerProvider vertices,
                                     int light, CallbackInfo ci) {
        if (!(entity instanceof MobEntity mob)) return;

        boolean filming = mob.getMainHandStack().isOf(ModItems.PHONE);
        boolean sceneBully = OutcastClient.getMobAnimationPose(mob) > 0;
        boolean activeBullying = OutcastClient.isNpcBullyingActive();
        if (!filming && !sceneBully && !activeBullying) return;

        if (outcast$npcModel == null) {
            var root = MinecraftClient.getInstance().getEntityModelLoader()
                .getModelPart(EntityModelLayers.PLAYER);
            outcast$npcModel = new PlayerEntityModel<>(root, false);
        }

        outcast$originalModel = this.model;
        @SuppressWarnings("unchecked")
        M npcModel = (M) (EntityModel<T>) (Object) outcast$npcModel;
        this.model = npcModel;

        // Prevent mob-specific render layers from trying to cast the new
        // player model back to ChickenEntityModel, SheepEntityModel, etc.
        outcast$originalFeatures = new ArrayList<>(this.features);
        this.features.clear();
    }

    @Inject(method = "method_4054", remap = false, at = @At("TAIL"))
    private void outcast$restoreOriginalModel(T entity, float yaw, float tickDelta,
                                              MatrixStack matrices,
                                              VertexConsumerProvider vertices,
                                              int light, CallbackInfo ci) {
        if (outcast$originalModel != null) {
            this.model = outcast$originalModel;
            outcast$originalModel = null;
        }
        if (outcast$originalFeatures != null) {
            this.features.clear();
            this.features.addAll(outcast$originalFeatures);
            outcast$originalFeatures = null;
        }
    }
}
