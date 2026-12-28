package com.spilmpns.outcast;

import com.spilmpns.outcast.mixin.LlamaSpitInvoker;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.LlamaEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;

/**
 * Species-specific reactions for the outcast system.
 * Llamas use their own vanilla spit projectile and animation.
 * Bosses are prioritized during the retaliation phase.
 */
public final class MobBehaviorSystem {
    private static final long LLAMA_SPIT_COOLDOWN = 100L;
    private static final Map<UUID, Long> NEXT_LLAMA_SPIT = new HashMap<>();

    private MobBehaviorSystem() {}

    public static void tick(MinecraftServer server) {
        long now = server.getTicks();
        if (now % 10L != 0L) return;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.isSpectator() || player.isCreative()) continue;
            ServerWorld world = player.getServerWorld();

            List<LlamaEntity> llamas = world.getEntitiesByClass(
                LlamaEntity.class,
                player.getBoundingBox().expand(8.0),
                llama -> llama.isAlive() && !llama.isRemoved()
                    && llama.squaredDistanceTo(player) <= 64.0
                    && now >= NEXT_LLAMA_SPIT.getOrDefault(llama.getUuid(), 0L)
            );

            for (LlamaEntity llama : llamas) {
                llama.lookAtEntity(player, 45.0F, 45.0F);
                ((LlamaSpitInvoker) llama).outcast$spitAt(player);
                NEXT_LLAMA_SPIT.put(llama.getUuid(), now + LLAMA_SPIT_COOLDOWN);
            }
        }

        if (now % 1200L == 0L) {
            NEXT_LLAMA_SPIT.keySet().removeIf(id -> {
                for (ServerWorld world : server.getWorlds()) {
                    if (world.getEntity(id) != null) return false;
                }
                return true;
            });
        }
    }

    public static boolean isBoss(MobEntity mob) {
        return mob instanceof EnderDragonEntity
            || mob instanceof WitherEntity
            || mob instanceof WardenEntity;
    }

    public static MobEntity chooseEscalationAttacker(List<MobEntity> attackers, Random random) {
        List<MobEntity> bosses = new ArrayList<>();
        for (MobEntity mob : attackers) {
            if (isBoss(mob)) bosses.add(mob);
        }

        if (!bosses.isEmpty() && random.nextFloat() < 0.75F) {
            return bosses.get(random.nextInt(bosses.size()));
        }
        return attackers.get(random.nextInt(attackers.size()));
    }
}
