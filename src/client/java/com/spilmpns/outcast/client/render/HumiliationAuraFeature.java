package com.spilmpns.outcast.client.render;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Draws the temporary humiliation effect as a translucent third player-model layer.
 * It uses the already-posed player model, so it follows skin, armor silhouette and animation.
 */
public final class HumiliationAuraFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    public HumiliationAuraFeature(
            FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                       AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
                       float tickDelta, float animationProgress, float headYaw, float headPitch) {
        if (!OutcastClient.hasUrineEffect(player.getUuid()) || player.isInvisible() || player.isSpectator()) {
            return;
        }

        matrices.push();
        // Slightly enlarge the duplicate model so the yellow veil reads as a separate outer layer.
        matrices.scale(1.035F, 1.025F, 1.035F);
        VertexConsumer vertices = vertexConsumers.getBuffer(
            RenderLayer.getEntityTranslucent(player.getSkinTextures().texture())
        );
        getContextModel().render(matrices, vertices, light, OverlayTexture.DEFAULT_UV, 0x78FFE000);
        matrices.pop();
    }
}
