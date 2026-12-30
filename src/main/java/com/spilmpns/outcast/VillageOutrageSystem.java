package com.spilmpns.outcast;

import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.world.poi.PointOfInterest;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class VillageOutrageSystem {
    private static final double VILLAGE_RADIUS = 32.0;
    private static final long PUNISHMENT_DURATION = 160L;
    private static final float HEALTH_FLOOR = 4.0F;

    private static final Map<UUID, Punishment> ACTIVE = new HashMap<>();

    private VillageOutrageSystem() {}

    /** Drops server-scoped pursuit state before another world is loaded. */
    public static void reset(MinecraftServer server) {
        for (Punishment punishment : ACTIVE.values()) {
            for (ServerWorld world : server.getWorlds()) {
                for (UUID villagerId : punishment.residents) {
                    if (world.getEntity(villagerId) instanceof VillagerEntity villager) {
                        villager.getNavigation().stop();
                        villager.setTarget(null);
                    }
                }
            }
        }
        ACTIVE.clear();
    }

    public static boolean isVillageArea(ServerWorld world, BlockPos pos) {
        return !findResidents(world, pos).isEmpty();
    }

    /**
     * Returns false when the block is protected as village property and the
     * village retaliation event has been started.
     */
    public static boolean allowBlockBreak(ServerWorld world, ServerPlayerEntity player,
                                          BlockPos pos, BlockState state) {
        if (player.isCreative() || player.isSpectator()) return true;

        List<VillagerEntity> residents = findResidents(world, pos);
        if (residents.isEmpty()) return true;

        boolean crop = state.isIn(BlockTags.CROPS);
        boolean chest = state.isOf(net.minecraft.block.Blocks.CHEST)
            || state.isOf(net.minecraft.block.Blocks.TRAPPED_CHEST);
        if (crop) {
            // Crops explicitly planted by this player are not village property.
            if (CropOwnershipState.get(world).getOwnedCrops().containsKey(pos)) return true;
        } else if (chest) {
            // A chest registered as player property must never be treated as village loot.
            if (ChestOwnershipState.get(world).isOwned(pos)) return true;
        } else if (!isVillageStructureBlock(state)) {
            return true;
        }

        startPunishment(world, player, residents);
        return false;
    }

    public static boolean onChestAccess(ServerWorld world, ServerPlayerEntity player, BlockPos pos) {
        if (player.isCreative() || player.isSpectator()) return false;
        if (ChestOwnershipState.get(world).isOwned(pos)) return false;
        List<VillagerEntity> residents = findResidents(world, pos);
        if (residents.isEmpty()) return false;
        startPunishment(world, player, residents);
        return true;
    }

    public static boolean onCropAccess(ServerWorld world, ServerPlayerEntity player, BlockPos pos) {
        if (player.isCreative() || player.isSpectator()
                || CropOwnershipState.get(world).getOwnedCrops().containsKey(pos)) {
            return false;
        }
        List<VillagerEntity> residents = findResidents(world, pos);
        if (residents.isEmpty()) return false;
        startPunishment(world, player, residents);
        return true;
    }

    /**
     * A first villager hit starts the village's ordinary retaliation.
     * Hitting a villager again while the crowd is active removes the restraint.
     */
    public static void onVillagerAttacked(ServerWorld world, ServerPlayerEntity player,
                                          VillagerEntity target) {
        if (player.isCreative() || player.isSpectator()) return;

        List<VillagerEntity> residents = findResidents(world, target.getBlockPos());
        if (residents.isEmpty()) return;

        Punishment active = ACTIVE.get(player.getUuid());
        if (active == null) {
            startPunishment(world, player, residents);
            return;
        }

        if (active.residents.contains(target.getUuid()) && !active.strong) {
            active.strong = true;
            active.nextHit = Math.min(active.nextHit, world.getServer().getTicks());
            player.sendMessage(net.minecraft.text.Text.literal(
                "Ты ударил жителя во время наказания. Теперь они не будут сдерживаться."
            ).formatted(net.minecraft.util.Formatting.DARK_RED,
                net.minecraft.util.Formatting.BOLD), false);
        }
    }

    public static boolean isPunishing(UUID playerId) {
        return ACTIVE.containsKey(playerId);
    }

    public static void clear(ServerPlayerEntity player) {
        Punishment punishment = ACTIVE.remove(player.getUuid());
        if (punishment == null || player.getServer() == null) return;

        releaseResidents(player.getServer(), punishment, player.getUuid());
    }

    private static void releaseResidents(MinecraftServer server, Punishment punishment, UUID playerId) {
        // A resident may be referenced by another player's active punishment.
        // Release only villagers no longer owned by any remaining session, and
        // only clear a target that still points at the player being released.
        for (ServerWorld world : server.getWorlds()) {
            for (UUID villagerId : punishment.residents) {
                if (isResidentInUse(villagerId)) continue;
                if (world.getEntity(villagerId) instanceof VillagerEntity villager
                        && villager.getTarget() != null
                        && villager.getTarget().getUuid().equals(playerId)) {
                    villager.getNavigation().stop();
                    villager.setTarget(null);
                }
            }
        }
    }

    private static boolean isResidentInUse(UUID villagerId) {
        for (Punishment active : ACTIVE.values()) {
            if (active.residents.contains(villagerId)) return true;
        }
        return false;
    }

    public static void tick(MinecraftServer server) {
        long now = server.getTicks();
        Iterator<Map.Entry<UUID, Punishment>> iterator = ACTIVE.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, Punishment> entry = iterator.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            Punishment punishment = entry.getValue();

            if (player == null || !player.isAlive() || now >= punishment.endsAt) {
                if (player != null && player.isAlive()) {
                    player.sendMessage(net.minecraft.text.Text.literal(
                        "Жители решили, что с тебя пока хватит."
                    ), false);
                }
                iterator.remove();
                releaseResidents(server, punishment, entry.getKey());
                continue;
            }

            ServerWorld world = player.getServerWorld();
            if (now >= punishment.nextHit) {
                boolean playerDamaged = false;
                for (UUID villagerId : punishment.residents) {
                    if (world.getEntity(villagerId) instanceof VillagerEntity villager && villager.isAlive()) {
                        villager.lookAtEntity(player, 30.0F, 30.0F);
                        villager.getNavigation().startMovingTo(player, 1.15);

                        double distance = villager.squaredDistanceTo(player);
                        if (distance <= 16.0) {
                            villager.swingHand(Hand.MAIN_HAND);
                        }
                        if (distance <= 6.25 && !playerDamaged) {
                            if (punishment.strong) {
                                player.damage(villager.getDamageSources().mobAttack(villager),
                                    Math.min(2.0F, player.getHealth()));
                            } else if (player.getHealth() > HEALTH_FLOOR) {
                                float damage = Math.min(1.0F, player.getHealth() - HEALTH_FLOOR);
                                player.damage(villager.getDamageSources().mobAttack(villager), damage);
                            }
                            playerDamaged = true;
                        }
                    }
                }
                punishment.nextHit = now + 20L;
            }
        }
    }

    private static void startPunishment(ServerWorld world, ServerPlayerEntity player,
                                        List<VillagerEntity> residents) {
        UUID playerId = player.getUuid();
        long now = world.getServer().getTicks();

        if (ACTIVE.containsKey(playerId)) return;

        // A villager can only belong to one active punishment at a time.
        // Otherwise two players in the same village compete for the same NPC
        // navigation target and one player's cleanup can break the other's event.
        List<VillagerEntity> availableResidents = residents.stream()
            .filter(villager -> !isResidentInUse(villager.getUuid()))
            .toList();
        if (availableResidents.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "Жители уже заняты другим разбирательством. Попробуй позже."
            ), false);
            return;
        }

        double centerX = 0.0;
        double centerZ = 0.0;
        List<UUID> residentIds = new ArrayList<>();
        for (VillagerEntity villager : availableResidents) {
            centerX += villager.getX();
            centerZ += villager.getZ();
            residentIds.add(villager.getUuid());
        }
        centerX /= availableResidents.size();
        centerZ /= availableResidents.size();

        BlockPos safePos = findOpenVillagePosition(world, centerX, centerZ);
        player.requestTeleport(safePos.getX() + 0.5, safePos.getY(), safePos.getZ() + 0.5);
        player.sendMessage(net.minecraft.text.Text.literal("ИЗГОЙ МНОГО СЕБЕ ПОЗВОЛЯЕТ")
            .formatted(net.minecraft.util.Formatting.DARK_RED, net.minecraft.util.Formatting.BOLD), false);

        ACTIVE.put(playerId, new Punishment(residentIds, now + PUNISHMENT_DURATION, now + 20L));
    }

    private static List<VillagerEntity> findResidents(ServerWorld world, BlockPos pos) {
        List<BlockPos> meetingPoints = world.getPointOfInterestStorage().getInCircle(
            type -> type.matchesKey(PointOfInterestTypes.MEETING),
            pos,
            (int) VILLAGE_RADIUS,
            PointOfInterestStorage.OccupationStatus.ANY
        ).map(PointOfInterest::getPos).toList();

        if (meetingPoints.isEmpty()) return List.of();

        BlockPos villageCenter = meetingPoints.stream()
            .min(Comparator.comparingDouble(point -> point.getSquaredDistance(pos)))
            .orElse(null);
        if (villageCenter == null || villageCenter.getSquaredDistance(pos)
                > VILLAGE_RADIUS * VILLAGE_RADIUS) {
            return List.of();
        }

        return world.getEntitiesByClass(
            VillagerEntity.class,
            new Box(villageCenter).expand(48.0),
            villager -> villager.isAlive() && !(villager instanceof SchoolNpcEntity)
        );
    }

    private static BlockPos findOpenVillagePosition(ServerWorld world, double centerX, double centerZ) {
        int baseX = (int) Math.floor(centerX);
        int baseZ = (int) Math.floor(centerZ);

        for (int radius = 0; radius <= 6; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = baseX + dx;
                    int z = baseZ + dz;
                    BlockPos top = world.getTopPosition(
                        Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                        new BlockPos(x, 0, z)
                    );
                    if (world.getBlockState(top).isAir()
                            && world.getBlockState(top.up()).isAir()
                            && !world.getBlockState(top.down()).isAir()) {
                        return top;
                    }
                }
            }
        }

        return world.getTopPosition(
            Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
            BlockPos.ofFloored(centerX, playerSafeY(world, centerX, centerZ), centerZ)
        );
    }

    private static int playerSafeY(ServerWorld world, double x, double z) {
        return world.getBottomY();
    }

    private static boolean isVillageStructureBlock(BlockState state) {
        String path = net.minecraft.registry.Registries.BLOCK.getId(state.getBlock()).getPath();
        return path.contains("planks") || path.contains("log") || path.contains("wood")
            || path.contains("stairs") || path.contains("slab") || path.contains("fence")
            || path.contains("door") || path.contains("trapdoor") || path.contains("glass")
            || path.contains("bed") || path.contains("brick") || path.contains("cobble")
            || path.contains("stone_brick") || path.contains("terracotta") || path.contains("wool")
            || path.contains("hay") || path.contains("lantern") || path.contains("torch")
            || path.contains("bell") || path.contains("composter") || path.contains("lectern")
            || path.contains("smoker") || path.contains("furnace") || path.contains("barrel")
            || path.contains("chest") || path.equals("crafting_table") || path.equals("bookshelf")
            || path.equals("cartography_table") || path.equals("fletching_table")
            || path.equals("smithing_table") || path.equals("grindstone") || path.equals("stonecutter");
    }

    private static final class Punishment {
        private final List<UUID> residents;
        private final long endsAt;
        private long nextHit;
        private boolean strong;

        private Punishment(List<UUID> residents, long endsAt, long nextHit) {
            this.residents = residents;
            this.endsAt = endsAt;
            this.nextHit = nextHit;
            this.strong = false;
        }
    }
}
