package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.ModItems;
import com.spilmpns.outcast.client.NpcHumanoidAvatars;
import com.spilmpns.outcast.client.NpcSkinTextures;
import com.spilmpns.outcast.client.DuelCatalogModelLoader;
import com.spilmpns.outcast.client.PhoneDuelModels;
import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.RenderLayer;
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
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(LivingEntityRenderer.class)
public abstract class MobNpcRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow protected M model;
    @Shadow @Final protected List<FeatureRenderer<T, M>> features;

    @Unique private static final double OUTCAST_SCENE_RADIUS_SQUARED = 256.0D;
    @Unique private M outcast$originalModel;
    @Unique private final java.util.Map<String, PlayerEntityModel<T>> outcast$npcModels = new java.util.HashMap<>();
    @Unique private List<FeatureRenderer<T, M>> outcast$cachedFeatures;
    @Unique private HeldItemFeatureRenderer<T, PlayerEntityModel<T>> outcast$heldItemFeature;
    @Unique private boolean outcast$npcRenderActive;

    @Unique
    private boolean outcast$isSceneParticipant(MobEntity mob) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null || client.world == null || mob.getWorld() != player.getWorld()) return false;
        // School characters must keep their individual appearance at every render
        // distance; the short radius is only an optimization for temporary scene mobs.
        // Any explicitly named mob is treated as an NPC and gets the same
        // Steve-shaped humanoid body, even when it is far from the local player.
        if (mob.hasCustomName()) return true;
        if (mob.squaredDistanceTo(player) > OUTCAST_SCENE_RADIUS_SQUARED) return false;
        return PhoneDuelModels.isPhoneFighter(mob)
            || OutcastClient.getMobAnimationPose(mob) > 0
            || mob.getMainHandStack().isOf(ModItems.BULLY_PHONE);
    }

    @Unique
    private boolean outcast$isFemaleSchoolCharacter(MobEntity mob) {
        if (!mob.hasCustomName()) return false;
        return switch (mob.getCustomName().getString()) {
            case "Анна Волкова", "София Белова", "Ева Миронова",
                 "Мария Лебедева", "Алиса Павлова", "Вера Смирнова",
                 "Учительница Елена" -> true;
            default -> false;
        };
    }

    // Override the render layer directly instead of redirecting an inherited getTexture call.
    // This avoids relying on the bytecode owner chosen for the inherited invocation.
    @Inject(method = "method_24302", remap = false, at = @At("HEAD"), cancellable = true)
    private void outcast$usePurposeMadeNpcSkin(T entity, boolean showBody, boolean translucent,
                                                boolean showOutline,
                                                CallbackInfoReturnable<RenderLayer> cir) {
        if (entity instanceof MobEntity mob && outcast$isSceneParticipant(mob)) {
            String key = mob.getType().getTranslationKey();
            Identifier texture = PhoneDuelModels.isPhoneFighter(mob)
                ? PhoneDuelModels.textureFor(mob)
                : (mob.hasCustomName() && NpcSkinTextures.isSchoolCharacter(mob.getCustomName().getString()))
                    ? NpcSkinTextures.forSchoolCharacter(mob.getCustomName().getString())
                    : DuelCatalogModelLoader.hasDefinition(key)
                    ? DuelCatalogModelLoader.textureFor(key,
                        ((EntityRendererTextureInvoker) (Object) this).outcast$invokeGetTexture(entity))
                    : NpcHumanoidAvatars.textureFor(NpcHumanoidAvatars.kindForTranslationKey(key), key);
            cir.setReturnValue(RenderLayer.getEntityCutoutNoCull(texture));
        }
    }

    @Inject(method = "method_4054", remap = false, at = @At("HEAD"))
    private void outcast$useNpcModel(T entity, float yaw, float tickDelta,
                                     MatrixStack matrices,
                                     VertexConsumerProvider vertices,
                                     int light, CallbackInfo ci) {
        if (!(entity instanceof MobEntity mob) || !outcast$isSceneParticipant(mob)) return;
        if (PhoneDuelModels.isPhoneFighter(mob)) {
            // The phone fighters are intentionally larger than ordinary school NPCs.
            matrices.scale(1.4F, 1.4F, 1.4F);
        } else if (mob.hasCustomName() && NpcSkinTextures.isSchoolCharacter(mob.getCustomName().getString())) {
            // Small per-character height differences keep the school roster from looking cloned.
            String name = mob.getCustomName().getString();
            float scale = switch (name) {
                case "Задира Боб" -> 1.35F;
                case "Дядька" -> 1.12F;
                case "Учительница Елена" -> 1.04F;
                case "Максим Орлов", "Даниил Крылов", "Илья Соколов", "Артём Фомин",
                     "Кирилл Егоров", "Никита Жуков" -> 1.02F;
                default -> 0.98F;
            };
            matrices.scale(scale, scale, scale);
        }
        String translationKey = mob.getType().getTranslationKey();
        String modelKey = PhoneDuelModels.isPhoneFighter(mob)
            ? (PhoneDuelModels.isIphone(mob) ? "outcast:phone_iphone" : "outcast:phone_samsung")
            : mob.hasCustomName() && NpcSkinTextures.isSchoolCharacter(mob.getCustomName().getString())
                ? "outcast:school:" + mob.getCustomName().getString()
                : translationKey;
        PlayerEntityModel<T> npcModel = outcast$npcModels.computeIfAbsent(modelKey, key -> {
            if (PhoneDuelModels.isPhoneFighter(mob)) {
                return PhoneDuelModels.createModel(PhoneDuelModels.isIphone(mob));
            }
            // School NPCs use the vanilla player geometry only: Steve for
            // male characters and Alex (slim arms) for female characters.
            // Hair, clothing and all visible details must come from their skin PNGs.
            boolean slimArms = mob.hasCustomName()
                && NpcSkinTextures.isSchoolCharacter(mob.getCustomName().getString())
                && outcast$isFemaleSchoolCharacter(mob);
            var root = MinecraftClient.getInstance().getEntityModelLoader()
                .getModelPart(slimArms ? EntityModelLayers.PLAYER_SLIM : EntityModelLayers.PLAYER);
            return new PlayerEntityModel<>(root, slimArms);
        });
        if (npcModel == null) {
            var root = MinecraftClient.getInstance().getEntityModelLoader()
                .getModelPart(EntityModelLayers.PLAYER);
            npcModel = new PlayerEntityModel<>(root, false);
        }
        this.outcast$originalModel = this.model;
        @SuppressWarnings("unchecked")
        M typedNpcModel = (M) (EntityModel<T>) (Object) npcModel;
        this.model = typedNpcModel;
        if (outcast$cachedFeatures == null) outcast$cachedFeatures = new ArrayList<>(this.features);
        this.features.clear();
        if (outcast$heldItemFeature == null) {
            @SuppressWarnings("unchecked")
            FeatureRendererContext<T, PlayerEntityModel<T>> context =
                (FeatureRendererContext<T, PlayerEntityModel<T>>) (Object) this;
            outcast$heldItemFeature = new HeldItemFeatureRenderer<>(
                context, MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer());
        }
        @SuppressWarnings("unchecked")
        FeatureRenderer<T, M> heldItemFeature =
            (FeatureRenderer<T, M>) (FeatureRenderer<?, ?>) outcast$heldItemFeature;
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
            this.model = outcast$originalModel;
            this.outcast$originalModel = null;
        }
        if (outcast$cachedFeatures != null) {
            this.features.clear();
            this.features.addAll(outcast$cachedFeatures);
        }
        this.outcast$npcRenderActive = false;
    }
}
