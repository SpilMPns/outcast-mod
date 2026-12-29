package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.ModItems;
import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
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
 * Converts only mobs visibly participating in the current OUTCAST scene.
 * A participant must be the marked bully or an observer holding the bully iPhone 17,
 * and must remain within the local player's scene radius.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class MobNpcRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow protected M model;
    @Shadow @Final protected List<FeatureRenderer<T, M>> features;

    @Unique private static final double OUTCAST_SCENE_RADIUS_SQUARED = 256.0D; // 16 blocks
    @Unique private M outcast$originalModel;
    @Unique private PlayerEntityModel<T> outcast$npcModel;
    @Unique private List<FeatureRenderer<T, M>> outcast$cachedFeatures;
    @Unique private HeldItemFeatureRenderer<T, PlayerEntityModel<T>> outcast$heldItemFeature;
    @Unique private boolean outcast$npcRenderActive;

    @Unique
    private boolean outcast$isSceneParticipant(MobEntity mob) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null || client.world == null || mob.getWorld() != player.getWorld()) return false;
        if (mob.squaredDistanceTo(player) > OUTCAST_SCENE_RADIUS_SQUARED) return false;

        boolean markedBully = OutcastClient.getMobAnimationPose(mob) > 0;
        boolean filmingObserver = mob.getMainHandStack().isOf(ModItems.BULLY_PHONE);
        return markedBully || filmingObserver;
    }

    @Inject(method = "method_4054", remap = false, at = @At("HEAD"))
    private void outcast$useNpcModel(T entity, float yaw, float tickDelta,
                                     MatrixStack matrices,
                                     VertexConsumerProvider vertices,
                                     int light, CallbackInfo ci) {
        if (!(entity instanceof MobEntity mob) || !outcast$isSceneParticipant(mob)) return;

        if (outcast$npcModel == null) {
            var root = MinecraftClient.getInstance().getEntityModelLoader()
                .getModelPart(EntityModelLayers.PLAYER);
            outcast$npcModel = new PlayerEntityModel<>(root, false);
        }

        this.outcast$originalModel = this.model;
        @SuppressWarnings("unchecked")
        M npcModel = (M) (EntityModel<T>) (Object) outcast$npcModel;
        this.model = npcModel;

        // Cache the renderer's feature list once; avoid allocating a new list every frame.
        if (outcast$cachedFeatures == null) {
            outcast$cachedFeatures = new ArrayList<>(this.features);
        }
        this.features.clear();

        // Generic mob renderers do not all have a held-item layer. Add one that
        // uses the temporary player model so the mob's iPhone is visible in-hand.
        if (outcast$heldItemFeature == null) {
            @SuppressWarnings("unchecked")
            FeatureRendererContext<T, PlayerEntityModel<T>> context =
                (FeatureRendererContext<T, PlayerEntityModel<T>>) (Object) this;
            outcast$heldItemFeature = new HeldItemFeatureRenderer<>(
                context, MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer());
        }
        @SuppressWarnings("unchecked")
        FeatureRenderer<T, M> heldItemFeature = (FeatureRenderer<T, M>) (FeatureRenderer<?, ?>) outcast$heldItemFeature;
        this.features.add(heldItemFeature);
        this.outcast$npcRenderActive = true;
    }

    @Inject(method = "method_4054", remap = false, at = @At("TAIL"))
    private void outcast$restoreOriginalModel(T entity, float yaw, float tickDelta,
                                              MatrixStack matrices,
                                              VertexConsumerProvider vertices,
                                              int light, CallbackInfo ci) {
        if (!outcast$npcRenderActive) return;

        if (outcast$originalModel != null) {
            this.model = this.outcast$originalModel;
            this.outcast$originalModel = null;
        }
        if (outcast$cachedFeatures != null) {
            this.features.clear();
            this.features.addAll(outcast$cachedFeatures);
        }
        this.outcast$npcRenderActive = false;
    }
}
