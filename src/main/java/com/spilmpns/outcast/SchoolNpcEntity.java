package com.spilmpns.outcast;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.ai.attribute.DefaultAttributeContainer;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/**
 * Dedicated humanoid school character. Unlike villagers, this entity has no
 * profession, trades, gossip, or villager brain/appearance.
 */
public final class SchoolNpcEntity extends PathAwareEntity {
    public static final EntityType<SchoolNpcEntity> TYPE = EntityType.Builder
        .create(SchoolNpcEntity::new, SpawnGroup.CREATURE)
        .dimensions(0.6F, 1.8F)
        .maxTrackingRange(10)
        .build("outcast:school_npc");

    public SchoolNpcEntity(EntityType<? extends SchoolNpcEntity> type, World world) {
        super(type, world);
    }

    public static void initialize() {
        net.minecraft.registry.Registries.ENTITY_TYPE.getId(TYPE);
        net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.ENTITY_TYPE,
            net.minecraft.util.Identifier.of("outcast", "school_npc"), TYPE);
        FabricDefaultAttributeRegistry.register(TYPE, createAttributes());
    }

    private static DefaultAttributeContainer.Builder createAttributes() {
        return PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.MAX_HEALTH, 20.0)
            .add(EntityAttributes.MOVEMENT_SPEED, 0.25)
            .add(EntityAttributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(6, new WanderAroundFarGoal(this, 0.65));
        this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
        this.goalSelector.add(8, new LookAroundGoal(this));
    }
}
