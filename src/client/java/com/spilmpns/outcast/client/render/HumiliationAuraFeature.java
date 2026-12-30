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

/** Draws an opaque yellow tint over the player model without making the player translucent. */
public final class HumiliationAuraFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    public HumiliationAuraFeature(
            FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                       AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
                       float tickDelta, float animationProgress, float headYaw, float headPitch) {
        int stage = OutcastClient.getUrineStage(player.getUuid());
        if (stage == 0 || player.isInvisible() || player.isSpectator()) return;

        // Opaque tint avoids the ghost-like semi-transparency of the previous alpha-blended layer.
        int tint = switch (stage) {
            case 1 -> 0xFFFFF0A8;
            case 2 -> 0xFFFFD900;
            default -> 0xFFFFFF00;
        };

        matrices.push();
        matrices.scale(1.025F, 1.015F, 1.025F);
        VertexConsumer vertices = vertexConsumers.getBuffer(
            RenderLayer.getEntityCutoutNoCull(player.getSkinTextures().texture())
        );
        getContextModel().render(matrices, vertices, light, OverlayTexture.DEFAULT_UV, tint);
        matrices.pop();
    }
}
