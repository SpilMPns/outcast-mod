package com.spilmpns.outcast;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Hand;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One-time, per-player public-shame event. The arena is built once near the
 * first eligible player and is deliberately retained after the event.
 */
public final class ShameEventSystem {
    private static final long DELAY = 12_000L;
    private static final long DURATION = 1_200L;
    private static final String DONE_TAG = "outcast_shame_done";
    private static final String ARENA_TAG_PREFIX = "outcast_shame_arena;";
    private static final Set<UUID> QUEUED_OR_DONE = new HashSet<>();
    private static final List<UUID> QUEUE = new ArrayList<>();
    private static final Map<UUID, ReturnPoint> RETURN_POINTS = new HashMap<>();
    private static final Map<UUID, Vec3d> ARENA_LOCK_POSITIONS = new HashMap<>();
    private static final String REPEAT_TAG_PREFIX = "outcast_shame_repeat_at;";
    private static final long SAMSUNG_REPEAT_DELAY = 12_000L;
    private static final Map<UUID, MobSnapshot> MOB_SNAPSHOTS = new HashMap<>();
    private static final Set<UUID> FILMERS = new HashSet<>();
    private static final Set<UUID> BULLIES = new HashSet<>();
    private static final Set<Integer> EVENT_MOB_ENTITY_IDS = new HashSet<>();
    private static BlockPos arenaCenter;
    private static ServerWorld arenaWorld;
    private static UUID activePlayer;
    private static long activeUntil;
    private static long nextTomatoAt;
    private static long nextInsultAt;
    private static long nextPhotoAt;
    private static int queueIndex;
    private static boolean queuePrepared;

    private ShameEventSystem() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ShameEventSystem::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> resetForServerStop(server));
    }

    /**
     * Clears all server-scoped event state before another world/server can be
     * started in the same client JVM. Player command tags remain persistent;
     * transient UUID queues, return points and world references must not.
     */
    private static void resetForServerStop(MinecraftServer server) {
        restoreMobs(server);
        QUEUED_OR_DONE.clear();
        QUEUE.clear();
        RETURN_POINTS.clear();
         MOB_SNAPSHOTS.clear();
        FILMERS.clear();
        BULLIES.clear();
        EVENT_MOB_ENTITY_IDS.clear();
        activePlayer = null;
        activeUntil = 0L;
        nextTomatoAt = 0L;
        nextInsultAt = 0L;
        nextPhotoAt = 0L;
        queueIndex = 0;
        queuePrepared = false;
        arenaCenter = null;
        arenaWorld = null;
    }

    /** Starts the persistent repeat cycle when a player chooses the Samsung path. */
    public static void onSamsungChoice(ServerPlayerEntity player) {
        player.removeCommandTag(DONE_TAG);
        QUEUED_OR_DONE.remove(player.getUuid());
        scheduleSamsungRepeat(player);
    }

    private static void scheduleSamsungRepeat(ServerPlayerEntity player) {
        long next = player.getServer().getOverworld().getTime() + SAMSUNG_REPEAT_DELAY;
        for (String tag : new HashSet<>(player.getCommandTags())) {
            if (tag.startsWith(REPEAT_TAG_PREFIX)) player.removeCommandTag(tag);
        }
        player.addCommandTag(REPEAT_TAG_PREFIX + next);
    }

    private static long getNextRepeatAt(ServerPlayerEntity player) {
        for (String tag : player.getCommandTags()) {
            if (!tag.startsWith(REPEAT_TAG_PREFIX)) continue;
            try {
                return Long.parseLong(tag.substring(REPEAT_TAG_PREFIX.length()));
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        return 0L;
    }

    public static boolean isActiveFor(ServerPlayerEntity player) {
        return !RoofEventSystem.isVanillaPlayer(player)
            && activePlayer != null && activePlayer.equals(player.getUuid());
    }

    /** True for the active plaza participant or anyone waiting in its queue. */
    public static boolean isQueuedOrActive(UUID playerId) {
        if (playerId == null) return false;
        if (activePlayer != null && activePlayer.equals(playerId)) return true;
        // Entries before queueIndex have already finished; do not keep those
        // players artificially isolated while later participants are waiting.
        for (int i = Math.max(0, queueIndex); i < QUEUE.size(); i++) {
            if (QUEUE.get(i).equals(playerId)) return true;
        }
        return false;
    }

    public static boolean hasPendingOrActiveEvent() {
        return activePlayer != null || queuePrepared;
    }

    /** Starts the existing plaza sequence immediately for phone-based testing. */
    public static void startTest(ServerPlayerEntity player) {
        if (activePlayer != null || queuePrepared || RoofEventSystem.isEventActive()
                || SchoolEventSystem.isLessonActive() || player.isCreative() || player.isSpectator()
                || !player.isAlive() || OutcastMod.hasActiveSession(player)
                || OutcastMod.isCurled(player) || TheftSystem.isKnockedDown(player)
                || VillageOutrageSystem.isPunishing(player.getUuid()) || SchoolEventSystem.isLocked(player)) {
            player.sendMessage(Text.literal("Сейчас нельзя запустить Площадь позора: другая сцена уже занята."), false); return;
        }
        if (arenaCenter == null && !createArenaNear(player)) return;
        if (arenaWorld != player.getServerWorld()) {
            player.sendMessage(Text.literal("Площадь позора уже привязана к другой локации."), false); return;
        }
        QUEUE.clear(); queuePrepared = false; queueIndex = 0;
        QUEUED_OR_DONE.add(player.getUuid());
        startFor(player, player.getServer().getOverworld().getTime());
    }

    /** Prevents bystanders from changing the shared plaza while one player's private event is running. */
    public static boolean blocksNonParticipantInteraction(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        return activePlayer != null && arenaWorld == world && arenaCenter != null
            && !activePlayer.equals(player.getUuid())
            && pos.isWithinDistance(arenaCenter, 13.0);
    }

    public static void onJoin(ServerPlayerEntity player) {
        if (arenaCenter == null) loadArenaFromPlayerTags(player);
        if (arenaCenter != null && arenaWorld != null) {
            player.addCommandTag(ARENA_TAG_PREFIX + arenaWorld.getRegistryKey().getValue() + ";"
                + arenaCenter.getX() + ";" + arenaCenter.getY() + ";" + arenaCenter.getZ());
        }
        if (player.getCommandTags().contains(DONE_TAG)) QUEUED_OR_DONE.add(player.getUuid());
    }

    public static void onLeave(ServerPlayerEntity player) {
        ReturnPoint leavingPoint = RETURN_POINTS.remove(player.getUuid());
        if (leavingPoint != null && leavingPoint.world.getServer() != null) {
            player.teleport(leavingPoint.world, leavingPoint.pos.x, leavingPoint.pos.y, leavingPoint.pos.z,
                leavingPoint.yaw, leavingPoint.pitch);
        }
        if (activePlayer != null && activePlayer.equals(player.getUuid())) {
            restoreMobs(player.getServer());
            EVENT_MOB_ENTITY_IDS.clear();
            RETURN_POINTS.remove(player.getUuid());
            activePlayer = null;
            // A started event is one-time even if its player disconnects mid-scene.
            if (RoofEventSystem.isSamsungPlayer(player)) {
                player.removeCommandTag(DONE_TAG);
                QUEUED_OR_DONE.remove(player.getUuid());
                scheduleSamsungRepeat(player);
            } else {
                player.addCommandTag(DONE_TAG);
                QUEUED_OR_DONE.add(player.getUuid());
            }
        } else if (!player.getCommandTags().contains(DONE_TAG)) {
            QUEUED_OR_DONE.remove(player.getUuid());
        }
    }

    private static void tick(MinecraftServer server) {
        long now = server.getTicks();
        if (activePlayer != null) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(activePlayer);
            if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()
                    || OutcastMod.hasActiveSession(player)) {
                if (player != null) finish(player, now);
                else { restoreMobs(server); activePlayer = null; }
            } else {
                tickActive(player, now);
            }
            return;
        }

        // Never start the next plaza participant while the rooftop scene is
        // active. An already-running plaza participant is allowed to finish;
        // the rooftop event will add them afterward.
        if (RoofEventSystem.isEventActive()) return;

        // Use persistent world age, not server uptime: restarts must not reset the ten-minute trigger.
        // Keep the lesson and plaza scenes mutually exclusive, without coupling their start timers.
        if (SchoolEventSystem.isLessonActive()) return;
        if (!queuePrepared && server.getOverworld().getTime() >= DELAY) {
            List<ServerPlayerEntity> eligible = new ArrayList<>();
            long worldAge = server.getOverworld().getTime();
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                boolean samsungRepeat = RoofEventSystem.isSamsungPlayer(player);
                if ((!samsungRepeat && (player.getCommandTags().contains(DONE_TAG)
                        || QUEUED_OR_DONE.contains(player.getUuid())))
                        || (samsungRepeat && worldAge < getNextRepeatAt(player))
                        || RoofEventSystem.isVanillaPlayer(player) || player.isCreative() || player.isSpectator()
                        || !player.isAlive() || OutcastMod.hasActiveSession(player) || OutcastMod.isCurled(player)
                        || TheftSystem.isKnockedDown(player) || VillageOutrageSystem.isPunishing(player.getUuid())) continue;
                eligible.add(player);
            }
            if (!eligible.isEmpty()) {
                // Pick the first player randomly; the rest of the same queue are randomized too.
                for (int i = eligible.size() - 1; i > 0; i--) {
                    int j = server.getOverworld().getRandom().nextInt(i + 1);
                    ServerPlayerEntity tmp = eligible.get(i);
                    eligible.set(i, eligible.get(j));
                    eligible.set(j, tmp);
                }
                ServerPlayerEntity first = eligible.get(0);
                if (arenaCenter == null && !createArenaNear(first)) return;
                QUEUE.clear();
                for (ServerPlayerEntity p : eligible) {
                    QUEUE.add(p.getUuid());
                    QUEUED_OR_DONE.add(p.getUuid());
                }
                queueIndex = 0;
                queuePrepared = true;
            }
        }

        while (queuePrepared && queueIndex < QUEUE.size()) {
            UUID id = QUEUE.get(queueIndex++);
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()
                    || RoofEventSystem.isVanillaPlayer(player)) {
                QUEUED_OR_DONE.remove(id);
                continue;
            }
            if (player.getCommandTags().contains(DONE_TAG)) continue;
            if (OutcastMod.hasActiveSession(player) || OutcastMod.isCurled(player)
                    || TheftSystem.isKnockedDown(player) || VillageOutrageSystem.isPunishing(player.getUuid())) {
                // Keep this participant queued until their independent event ends.
                queueIndex--;
                return;
            }
            startFor(player, now);
            return;
        }
        if (queuePrepared) {
            queuePrepared = false;
            QUEUE.clear();
            queueIndex = 0;
        }
    }

    private static boolean createArenaNear(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        BlockPos ground = findSchoolStyleGround(world, player.getBlockPos());
        if (ground == null) {
            player.sendMessage(Text.literal("Площадь позора не нашла ровную безопасную поверхность рядом. Событие будет повторено позже.")
                .formatted(Formatting.RED), false);
            return false;
        }
        arenaWorld = world;
        arenaCenter = ground.toImmutable();
        prepareArenaTerrain(world, arenaCenter);
        buildArena(world, arenaCenter);
        saveArenaForOnlinePlayers(player.getServer());
        return true;
    }

    private static void saveArenaForOnlinePlayers(MinecraftServer server) {
        ShameArenaLocationState.get(server).setLocation(arenaWorld, arenaCenter);
        String tag = ARENA_TAG_PREFIX + arenaWorld.getRegistryKey().getValue() + ";"
            + arenaCenter.getX() + ";" + arenaCenter.getY() + ";" + arenaCenter.getZ();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            for (String existing : new HashSet<>(player.getCommandTags())) {
                if (existing.startsWith(ARENA_TAG_PREFIX)) player.removeCommandTag(existing);
            }
            player.addCommandTag(tag);
        }
    }

    private static void loadArenaFromPlayerTags(ServerPlayerEntity player) {
        // Use the world-level record first. Player tags are only a legacy fallback,
        // because the first player to join after a restart may be a new player.
        ShameArenaLocationState.Location saved =
            ShameArenaLocationState.get(player.getServer()).getLocation(player.getServer());
        if (saved != null) {
            arenaWorld = saved.world();
            arenaCenter = saved.center();
            return;
        }
        for (String tag : player.getCommandTags()) {
            if (!tag.startsWith(ARENA_TAG_PREFIX)) continue;
            String[] parts = tag.substring(ARENA_TAG_PREFIX.length()).split(";");
            if (parts.length != 4) continue;
            try {
                RegistryKey<net.minecraft.world.World> key =
                    RegistryKey.of(RegistryKeys.WORLD, Identifier.of(parts[0]));
                ServerWorld savedWorld = player.getServer().getWorld(key);
                if (savedWorld == null) continue;
                arenaWorld = savedWorld;
                arenaCenter = new BlockPos(Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
                return;
            } catch (RuntimeException ignored) {
                // Ignore malformed player tags and let the next valid player restore the arena.
            }
        }
    }

    /**
     * Same placement philosophy as the school: find a dry solid center point,
     * then prepare the complete footprint instead of requiring natural flatness.
     */
    private static BlockPos findSchoolStyleGround(ServerWorld world, BlockPos playerPos) {
        BlockPos[] candidates = { playerPos.add(40,0,0), playerPos.add(-40,0,0),
            playerPos.add(0,0,40), playerPos.add(0,0,-40) };
        for (BlockPos candidate : candidates) {
            for (int radius = 0; radius <= 24; radius += 8) {
                for (int dx = -radius; dx <= radius; dx += 8) {
                    for (int dz = -radius; dz <= radius; dz += 8) {
                        BlockPos top = world.getTopPosition(
                            net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                            candidate.add(dx,0,dz));
                        BlockPos floor = top.down();
                        if (!world.getBlockState(floor).isSolidBlock(world,floor)
                                || !world.getFluidState(floor).isEmpty()
                                || floor.getY() <= world.getBottomY()+8
                                || floor.getY() >= world.getTopY()-24) continue;
                        // The arena excavates whole vertical columns. Protect the school
                        // by its X/Z footprint, not only at the candidate floor Y:
                        // a height mismatch must never allow the plaza to cut through classrooms.
                        boolean protectedArea = false;
                        for (int x=-9; x<=9 && !protectedArea; x++)
                            for (int z=-9; z<=9; z++)
                                if (SchoolEventSystem.isProtectedColumn(world, floor.add(x,0,z))) {
                                    protectedArea = true;
                                    break;
                                }
                        if (!protectedArea) return floor.toImmutable();
                    }
                }
            }
        }
        return null;
    }

    /** Uses the same terrain preparation limits as the school campus generator. */
    private static void prepareArenaTerrain(ServerWorld world, BlockPos center) {
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                // Include leaves in the heightmap so the whole canopy is cleared.
                BlockPos surface = world.getTopPosition(
                    net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,
                    center.add(x, 0, z));
                int surfaceY = surface.getY() - 1;
                // Clear from the actual top of foliage/terrain, not a capped height.
                for (int y = surfaceY; y >= center.getY() - 4; y--) {
                    BlockPos pos = new BlockPos(center.getX() + x, y, center.getZ() + z);
                    // Last-line safety: never alter a protected school block, even if
                    // a future placement check regresses.
                    if (SchoolEventSystem.isProtected(world, pos)) continue;
                    if (y >= center.getY()) {
                        world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
                    } else if (y == center.getY() - 1) {
                        world.setBlockState(pos, Blocks.STONE.getDefaultState(), 3);
                    }
                }
            }
        }
        // Keep a continuous foundation below the entire plaza.
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            BlockPos foundation = center.add(x, -1, z);
            if (!SchoolEventSystem.isProtected(world, foundation))
                world.setBlockState(foundation, Blocks.STONE.getDefaultState(), 3);
        }
    }

    private static void buildArena(ServerWorld world, BlockPos c) {
        // 25x25 plaza, raised stone-brick dais, podium and four stepped land-mob stands.
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            BlockPos p = c.add(x, 0, z);
            world.setBlockState(p, Blocks.STONE_BRICKS.getDefaultState(), 3);
            if (Math.abs(x) == 9 || Math.abs(z) == 9) world.setBlockState(p.up(), Blocks.POLISHED_ANDESITE.getDefaultState(), 3);
        }
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            world.setBlockState(c.add(x, 1, z), Blocks.POLISHED_DIORITE.getDefaultState(), 3);
        }
        world.setBlockState(c.up(1), Blocks.CHISELED_STONE_BRICKS.getDefaultState(), 3);
        world.setBlockState(c.up(2), Blocks.POLISHED_BLACKSTONE.getDefaultState(), 3);
        world.setBlockState(c.up(3), Blocks.POLISHED_BLACKSTONE.getDefaultState(), 3);
        world.setBlockState(c.add(0, 4, 0), Blocks.POLISHED_BLACKSTONE.getDefaultState(), 3);
        // Tribunes on four sides; stair rows form seats and keep the plaza readable.
        for (int side = 0; side < 4; side++) {
            for (int row = 0; row < 4; row++) for (int i = -4; i <= 4; i++) {
                int x = side == 0 || side == 2 ? i : side == 1 ? 6 + row : -6 - row;
                int z = side == 0 ? -6 - row : side == 1 || side == 3 ? i : 6 + row;
                world.setBlockState(c.add(x, row, z), Blocks.STONE_BRICK_STAIRS.getDefaultState(), 3);
            }
        }
        world.setBlockState(c.add(0, 1, -3), Blocks.POLISHED_BLACKSTONE_WALL.getDefaultState(), 3);
        world.setBlockState(c.add(0, 2, -3), Blocks.LANTERN.getDefaultState(), 3);
    }

    private static void startFor(ServerPlayerEntity player, long now) {
        if (arenaWorld == null || arenaCenter == null) {
            player.addCommandTag(DONE_TAG);
            return;
        }
        RETURN_POINTS.put(player.getUuid(), new ReturnPoint(player.getServerWorld(),
            player.getPos(), player.getYaw(), player.getPitch()));
        player.addCommandTag(DONE_TAG);
        activePlayer = player.getUuid();
        activeUntil = now + DURATION;
        nextTomatoAt = now;
        nextInsultAt = now;
        nextPhotoAt = now + 40L;
        ServerPlayNetworking.send(player, new ShameEventPayload(true,
            "МИРУ ОТВРАТИТЕЛЬНО ВАШЕ ПРИСУТСТВИЕ В НЁМ", (int) DURATION));
        OutcastMod.showVanillaTitle(player,
            Text.literal("МИРУ ОТВРАТИТЕЛЬНО ВАШЕ ПРИСУТСТВИЕ В НЁМ")
                .formatted(Formatting.DARK_RED, Formatting.BOLD),
            70);
        Vec3d lockPos = new Vec3d(arenaCenter.getX() + 0.5, arenaCenter.getY() + 5.0,
            arenaCenter.getZ() + 0.5);
        ARENA_LOCK_POSITIONS.put(player.getUuid(), lockPos);
        player.teleport(arenaWorld, lockPos.x, lockPos.y, lockPos.z, player.getYaw(), player.getPitch());
        player.setVelocity(Vec3d.ZERO);
        player.velocityModified = true;
        player.fallDistance = 0.0F;
        buildPlayerStocks(arenaWorld, arenaCenter);

        ServerPlayNetworking.send(player, new RecordingStatePayload(true));
        player.sendMessage(Text.literal("Площадь позора открыта. Продлится ровно минуту.")
            .formatted(Formatting.DARK_RED, Formatting.BOLD), false);
        player.sendMessage(Text.literal("Животных можно смотреть, гладить нельзя.")
            .formatted(Formatting.GOLD), false);
        gatherMobs(player);
    }

    private static void buildPlayerStocks(ServerWorld world, BlockPos center) {
        // Decorative wooden stocks around the player's fixed standing point.
        BlockPos feet = center.up(5);
        BlockState fence = Blocks.DARK_OAK_FENCE.getDefaultState();
        BlockState trapdoor = Blocks.DARK_OAK_TRAPDOOR.getDefaultState()
            .with(net.minecraft.block.TrapdoorBlock.OPEN, false)
            .with(net.minecraft.block.TrapdoorBlock.HALF, net.minecraft.block.enums.BlockHalf.BOTTOM);
        world.setBlockState(feet.add(-1, 0, 0), fence, 3);
        world.setBlockState(feet.add(1, 0, 0), fence, 3);
        world.setBlockState(feet.add(0, 0, -1), fence, 3);
        world.setBlockState(feet.add(0, 1, -1), trapdoor, 3);
    }

    private static void gatherMobs(ServerPlayerEntity player) {
        List<MobEntity> nearby = arenaWorld.getEntitiesByClass(MobEntity.class,
            player.getBoundingBox().expand(28.0),
            mob -> mob.isAlive() && mob.isOnGround() && !mob.isTouchingWater()
                && !(mob instanceof SchoolNpcEntity)
                && mob.getType().getSpawnGroup() != SpawnGroup.WATER_CREATURE
                && mob.getType().getSpawnGroup() != SpawnGroup.WATER_AMBIENT
                && mob.getType().getSpawnGroup() != SpawnGroup.UNDERGROUND_WATER_CREATURE
                && mob.getType().getSpawnGroup() != SpawnGroup.AXOLOTLS
                && !OutcastMod.isMobReservedForSession(mob.getUuid()));
        nearby.sort(Comparator.comparingDouble(m -> m.squaredDistanceTo(arenaCenter.toCenterPos())));
        int slot = 0;
        for (MobEntity mob : nearby) {
            if (slot >= 16) break;
            if (mob.isTouchingWater() || !mob.isOnGround()) continue;
            MOB_SNAPSHOTS.put(mob.getUuid(), new MobSnapshot((ServerWorld) mob.getWorld(), mob.getPos(),
                mob.getYaw(), mob.getPitch(), mob.isAiDisabled(), mob.isInvulnerable(),
                mob.getMainHandStack().copy()));
            // Event mobs are protected from outside projectiles and attacks while
            // staged, then their original invulnerability state is restored.
            mob.setInvulnerable(true);
            mob.setTarget(null);
            mob.getNavigation().stop();
            mob.setAiDisabled(true);
            EVENT_MOB_ENTITY_IDS.add(mob.getId());
            ServerPlayNetworking.send(player, new MobAnimationPayload(mob.getId(), 1));
            int side = slot % 4;
            int row = slot / 4;
            double x = arenaCenter.getX() + (side == 0 || side == 2 ? 0 : side == 1 ? 6 + row : -6 - row);
            double z = arenaCenter.getZ() + (side == 0 ? -6 - row : side == 2 ? 6 + row : 0);
            mob.teleport(arenaWorld, x + 0.5, arenaCenter.getY() + 1.0 + row, z + 0.5,
                java.util.Set.of(), mob.getYaw(), mob.getPitch());
            if ((slot & 1) == 0) {
                BULLIES.add(mob.getUuid());
            } else {
                FILMERS.add(mob.getUuid());
                mob.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.BULLY_PHONE));
            }
            slot++;
        }
    }

    private static void keepBystandersOut(ServerPlayerEntity active) {
        if (arenaWorld == null || arenaCenter == null) return;
        Vec3d center = arenaCenter.toCenterPos();
        for (ServerPlayerEntity bystander : active.getServer().getPlayerManager().getPlayerList()) {
            if (bystander.getUuid().equals(active.getUuid()) || bystander.getServerWorld() != arenaWorld
                    || bystander.squaredDistanceTo(center) >= 13.0 * 13.0) continue;
            Vec3d direction = bystander.getPos().subtract(center);
            direction = new Vec3d(direction.x, 0.0, direction.z);
            if (direction.lengthSquared() < 0.01) direction = new Vec3d(1.0, 0.0, 0.0);
            direction = direction.normalize();
            for (int radius = 15; radius <= 20; radius++) {
                BlockPos feet = arenaWorld.getTopPosition(
                    net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    arenaCenter.add((int)Math.round(direction.x * radius), 0,
                        (int)Math.round(direction.z * radius)));
                BlockPos floor = feet.down();
                if (!arenaWorld.getBlockState(floor).isSolidBlock(arenaWorld, floor)
                        || !arenaWorld.getFluidState(floor).isEmpty()
                        || !arenaWorld.getBlockState(feet).isAir()
                        || !arenaWorld.getBlockState(feet.up()).isAir()) continue;
                bystander.teleport(arenaWorld, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5,
                    bystander.getYaw(), bystander.getPitch());
                break;
            }
        }
    }

    private static void tickActive(ServerPlayerEntity player, long now) {
        Vec3d lockPos = ARENA_LOCK_POSITIONS.get(player.getUuid());
        if (lockPos != null) {
            // Reassert the exact server-side position every tick; velocity-only
            // locking still permits small client-prediction drift.
            player.refreshPositionAndAngles(lockPos.x, lockPos.y, lockPos.z,
                player.getYaw(), player.getPitch());
            player.setVelocity(Vec3d.ZERO);
            player.velocityModified = true;
            player.fallDistance = 0.0F;
        }
        player.setSprinting(false);
        keepBystandersOut(player);
        for (UUID mobId : BULLIES) {
            Entity entity = arenaWorld.getEntity(mobId);
            if (entity instanceof MobEntity mob) mob.lookAtEntity(player, 360.0F, 360.0F);
        }
        for (UUID mobId : FILMERS) {
            Entity entity = arenaWorld.getEntity(mobId);
            if (entity instanceof MobEntity mob) mob.lookAtEntity(player, 360.0F, 360.0F);
        }
        if (now >= nextInsultAt) {
            if (!BULLIES.isEmpty()) {
                String[] lines = {"Даже табуретка полезнее тебя.", "Ты — главный позор этой площади.",
                    "Мы собрались, чтобы всем стало ясно: тебя тут не ждали.",
                    "Твоё присутствие — единственное, что портит этот вид."};
                UUID speakerId = BULLIES.stream().skip(player.getRandom().nextInt(BULLIES.size())).findFirst().orElse(null);
                Entity speaker = speakerId == null ? null : arenaWorld.getEntity(speakerId);
                String line = lines[player.getRandom().nextInt(lines.length)];
                String prefix = speaker instanceof MobEntity mob
                    ? "[" + mob.getType().getName().getString() + "] " : "[Толпа] ";
                player.sendMessage(Text.literal(prefix + line).formatted(Formatting.RED, Formatting.BOLD), false);
            }
            nextInsultAt = now + 40L;
        }
        if (now >= nextPhotoAt && !FILMERS.isEmpty()) {
            UUID cameraId = FILMERS.stream().skip(player.getRandom().nextInt(FILMERS.size())).findFirst().orElse(null);
            Entity camera = cameraId == null ? null : arenaWorld.getEntity(cameraId);
            if (camera instanceof MobEntity mob) {
                ServerPlayNetworking.send(player, new PhonePhotoPayload(player.getUuid(), mob.getId()));
            }
            nextPhotoAt = now + 100L;
        }
        if (now >= nextTomatoAt) {
            for (UUID id : BULLIES) {
                Entity e = arenaWorld.getEntity(id);
                if (!(e instanceof MobEntity mob) || !mob.isAlive()) continue;
                // Use a real thrown projectile (snowball physics), but render
                // the mod's tomato item instead of a dropped item entity.
                SnowballEntity tomato = new SnowballEntity(arenaWorld, mob);
                tomato.setItem(new ItemStack(ModItems.TOMATO));
                tomato.setVelocity(mob, mob.getPitch(), mob.getYaw(), 0.0F, 1.25F, 0.0F);
                arenaWorld.spawnEntity(tomato);
                arenaWorld.spawnParticles(ParticleTypes.SPIT, mob.getX(), mob.getY() + mob.getHeight() * 0.7,
                    mob.getZ(), 3, 0.08, 0.08, 0.08, 0.04);
            }
            nextTomatoAt = now + 18L;
        }
        if (now >= activeUntil) finish(player, now);
    }

    private static void finish(ServerPlayerEntity player, long now) {
        ServerPlayNetworking.send(player, new ShameEventPayload(false, "", 0));
        ServerPlayNetworking.send(player, new RecordingStatePayload(false));
        for (int entityId : EVENT_MOB_ENTITY_IDS) {
            ServerPlayNetworking.send(player, new MobAnimationPayload(entityId, 0));
        }
        EVENT_MOB_ENTITY_IDS.clear();
        restoreMobs(player.getServer());
        ARENA_LOCK_POSITIONS.remove(player.getUuid());
        ReturnPoint point = RETURN_POINTS.remove(player.getUuid());
        if (point != null && point.world.getServer() != null) {
            player.teleport(point.world, point.pos.x, point.pos.y, point.pos.z, point.yaw, point.pitch);
            player.setVelocity(Vec3d.ZERO);
            player.velocityModified = true;
        }
        player.sendMessage(Text.literal("Позор окончен. Площадь останется здесь навсегда.")
            .formatted(Formatting.GRAY), false);
        if (RoofEventSystem.isSamsungPlayer(player)) {
            // Samsung choice ends major story events, but leaves periodic shame-square events.
            player.removeCommandTag(DONE_TAG);
            QUEUED_OR_DONE.remove(player.getUuid());
            scheduleSamsungRepeat(player);
        }
        activePlayer = null;
    }

    private static void restoreMobs(MinecraftServer server) {
        // Snapshots hold their original ServerWorld, so restoration does not
        // depend on the disconnect callback still having a non-null server ref.
        for (Map.Entry<UUID, MobSnapshot> entry : MOB_SNAPSHOTS.entrySet()) {
            MobSnapshot snap = entry.getValue();
            Entity entity = snap.world.getEntity(entry.getKey());
            if (entity instanceof MobEntity mob) {
                mob.teleport(snap.world, snap.pos.x, snap.pos.y, snap.pos.z,
                    java.util.Set.of(), snap.yaw, snap.pitch);
                mob.setAiDisabled(snap.aiDisabled);
                mob.setInvulnerable(snap.invulnerable);
                mob.setStackInHand(Hand.MAIN_HAND, snap.mainHand.copy());
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
        }
        MOB_SNAPSHOTS.clear();
        FILMERS.clear();
        BULLIES.clear();
    }

    private record ReturnPoint(ServerWorld world, Vec3d pos, float yaw, float pitch) {}
    private record MobSnapshot(ServerWorld world, Vec3d pos, float yaw, float pitch,
                               boolean aiDisabled, boolean invulnerable, ItemStack mainHand) {}
}
