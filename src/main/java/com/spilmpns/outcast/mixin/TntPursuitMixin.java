package com.spilmpns.outcast.mixin;

import net.minecraft.entity.TntEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes player-ignited TNT pursue only its recorded igniter.
 * Vanilla TntEntity stores the igniting living entity as its owner.
 */
@Mixin(TntEntity.class)
public abstract class TntPursuitMixin {
    @Unique private Vec3d outcast$lastPosition;
    @Unique private int outcast$stuckTicks;
    @Unique private int outcast$teleportCooldown;

    @Inject(method = "tick", at = @At("TAIL"))
    private void outcast$pursueIgniter(CallbackInfo ci) {
        TntEntity tnt = (TntEntity) (Object) this;
        if (!(tnt.getWorld() instanceof ServerWorld world)
                || !(tnt.getOwner() instanceof ServerPlayerEntity owner)
                || !owner.isAlive()
                || owner.getWorld() != world) {
            outcast$lastPosition = tnt.getPos();
            outcast$stuckTicks = 0;
            return;
        }

        Vec3d position = tnt.getPos();
        if (outcast$lastPosition != null
                && position.squaredDistanceTo(outcast$lastPosition) < 0.0025) {
            outcast$stuckTicks++;
        } else {
            outcast$stuckTicks = 0;
        }
        outcast$lastPosition = position;
        if (outcast$teleportCooldown > 0) outcast$teleportCooldown--;

        Vec3d toOwner = owner.getPos().subtract(position);
        double distanceSquared = toOwner.lengthSquared();

        // If the player has escaped far away, close the gap immediately.
        // A shorter teleport cooldown prevents repeated position snapping.
        if (outcast$teleportCooldown == 0
                && (distanceSquared > 576.0 || outcast$stuckTicks >= 8)) {
            if (outcast$teleportNearOwner(tnt, world, owner)) {
                outcast$teleportCooldown = 12;
                outcast$stuckTicks = 0;
                outcast$lastPosition = tnt.getPos();
                tnt.setVelocity(0.0, 0.12, 0.0);
                tnt.velocityModified = true;
                return;
            }
        }

        // Strong, direct pursuit; vanilla TNT gravity and fuse still remain active.
        toOwner = owner.getPos().add(0.0, owner.getHeight() * 0.35, 0.0).subtract(position);
        Vec3d direction = toOwner.normalize();
        double speed = distanceSquared > 100.0 ? 0.78 : 0.62;
        tnt.setVelocity(direction.x * speed, direction.y * speed + 0.10, direction.z * speed);
        tnt.velocityModified = true;
    }

    @Unique
    private boolean outcast$teleportNearOwner(TntEntity tnt, ServerWorld world, ServerPlayerEntity owner) {
        Vec3d away = tnt.getPos().subtract(owner.getPos());
        Vec3d horizontal = new Vec3d(away.x, 0.0, away.z);
        if (horizontal.lengthSquared() < 0.001) {
            double yaw = Math.toRadians(owner.getYaw());
            horizontal = new Vec3d(-Math.sin(yaw), 0.0, Math.cos(yaw));
        } else {
            horizontal = horizontal.normalize();
        }

        // Try several clear positions around the igniter, not inside their hitbox.
        for (int i = 0; i < 8; i++) {
            double angle = (Math.PI * 2.0 * i) / 8.0;
            double x = horizontal.x * Math.cos(angle) - horizontal.z * Math.sin(angle);
            double z = horizontal.x * Math.sin(angle) + horizontal.z * Math.cos(angle);
            double targetX = owner.getX() + x * 2.6;
            double targetY = owner.getY() + 0.6;
            double targetZ = owner.getZ() + z * 2.6;
            Box targetBox = tnt.getBoundingBox().offset(
                targetX - tnt.getX(), targetY - tnt.getY(), targetZ - tnt.getZ());
            if (world.isSpaceEmpty(tnt, targetBox)
                    && world.getWorldBorder().contains(BlockPos.ofFloored(targetX, targetY, targetZ))) {
                tnt.setPosition(targetX, targetY, targetZ);
                return true;
            }
        }
        return false;
    }
}