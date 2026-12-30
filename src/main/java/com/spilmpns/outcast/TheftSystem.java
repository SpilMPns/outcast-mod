package com.spilmpns.outcast;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TheftSystem {
    private static final List<PendingChest> PENDING = new ArrayList<>();
    private static final Map<UUID, TargetChest> ACTIVE_THIEVES = new HashMap<>();
    private static final Map<UUID, Long> NEXT_THEFT = new HashMap<>();
    private static final Map<UUID, KnockdownState> KNOCKDOWN_UNTIL = new HashMap<>();
    private static final long THEFT_COOLDOWN = 20L * 60L;
    private static final long KNOCKDOWN_DURATION = 30L;

    private TheftSystem() {}

    /** Clears transient state when the owning server stops. */
    public static void reset(MinecraftServer server) {
        for (Map.Entry<UUID, TargetChest> entry : ACTIVE_THIEVES.entrySet()) {
            for (ServerWorld world : server.getWorlds()) {
                if (world.getEntity(entry.getKey()) instanceof MobEntity mob) {
                    mob.getNavigation().stop();
                    mob.setTarget(null);
                    break;
                }
            }
        }
        for (Map.Entry<UUID, KnockdownState> entry : KNOCKDOWN_UNTIL.entrySet()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player != null) {
                player.setSwimming(entry.getValue().wasSwimming() && player.isTouchingWater());
            }
        }
        PENDING.clear();
        ACTIVE_THIEVES.clear();
        NEXT_THEFT.clear();
        KNOCKDOWN_UNTIL.clear();
    }

    public static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand,
                                          net.minecraft.util.hit.BlockHitResult hit) {
        if (world.isClient() || !(world instanceof ServerWorld serverWorld)
                || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        BlockPos clicked = hit.getBlockPos().toImmutable();
        if (serverWorld.getBlockState(clicked).isIn(BlockTags.CROPS)
                && VillageOutrageSystem.onCropAccess(serverWorld, serverPlayer, clicked)) {
            return ActionResult.FAIL;
        }

        if (isChest(serverWorld, clicked)) {
            ChestOwnershipState ownership = ChestOwnershipState.get(serverWorld);
            if (!ownership.isOwned(clicked)) {
                if (VillageOutrageSystem.onChestAccess(serverWorld, serverPlayer, clicked)) {
                    return ActionResult.FAIL;
                }
            }
        }

        ItemStack held = player.getStackInHand(hand);
        BlockPos placementPos = clicked.offset(hit.getSide()).toImmutable();
        if (!isChest(serverWorld, placementPos)
                && (held.isOf(Blocks.CHEST.asItem()) || held.isOf(Blocks.TRAPPED_CHEST.asItem()))) {
            PENDING.add(new PendingChest(serverWorld, placementPos, serverPlayer.getUuid()));
        }
        return ActionResult.PASS;
    }

    public static boolean isKnockedDown(ServerPlayerEntity player) {
        return KNOCKDOWN_UNTIL.containsKey(player.getUuid());
    }

    public static boolean stealInventoryItem(ServerPlayerEntity player, MobEntity bully) {
        List<Integer> occupied = new ArrayList<>();
        for (int slot = 0; slot < Math.min(36, player.getInventory().size()); slot++) {
            ItemStack candidate = player.getInventory().getStack(slot);
            if (!candidate.isEmpty() && !candidate.isOf(ModItems.PHONE)) occupied.add(slot);
        }
        if (occupied.isEmpty()) return false;

        int slot = occupied.get(player.getRandom().nextInt(occupied.size()));
        ItemStack stolen = player.getInventory().removeStack(slot, 1);
        if (stolen.isEmpty()) return false;

        if (bully.getMainHandStack().isEmpty()) {
            bully.setStackInHand(Hand.MAIN_HAND, stolen);
        } else if (bully.getOffHandStack().isEmpty()) {
            bully.setStackInHand(Hand.OFF_HAND, stolen);
        } else {
            bully.dropStack(stolen);
        }

        net.minecraft.util.math.Vec3d away = player.getPos().subtract(bully.getPos()).normalize().multiply(0.65);
        player.setVelocity(player.getVelocity().add(away.x, 0.12, away.z));
        player.velocityModified = true;
        boolean wasSwimming = player.isSwimming();
        player.setSwimming(true);
        player.setSprinting(false);
        KNOCKDOWN_UNTIL.put(player.getUuid(), new KnockdownState(
            player.getServer().getTicks() + KNOCKDOWN_DURATION,
            wasSwimming
        ));
        player.sendMessage(net.minecraft.text.Text.literal(
            "Тебя сбили с ног и стащили предмет из инвентаря!"
        ).formatted(net.minecraft.util.Formatting.DARK_RED, net.minecraft.util.Formatting.BOLD), false);
        return true;
    }

    public static void clearPlayerEffects(ServerPlayerEntity player) {
        KnockdownState state = KNOCKDOWN_UNTIL.remove(player.getUuid());
        if (state != null) {
            player.setSwimming(state.wasSwimming() && player.isTouchingWater());
        }
    }

    public static void onBlockBroken(ServerWorld world, BlockPos pos) {
        ChestOwnershipState.get(world).remove(pos);
        ACTIVE_THIEVES.entrySet().removeIf(entry -> entry.getValue().pos.equals(pos));
    }

    public static void tickWorld(ServerWorld world) {
        Iterator<PendingChest> pending = PENDING.iterator();
        while (pending.hasNext()) {
            PendingChest chest = pending.next();
            if (chest.world != world) continue;
            if (isChest(world, chest.pos)) {
                claimChestAndNeighbors(world, chest.pos, chest.owner);
            }
            pending.remove();
        }

        long now = world.getServer().getTicks();
        Iterator<Map.Entry<UUID, KnockdownState>> knockdowns = KNOCKDOWN_UNTIL.entrySet().iterator();
        while (knockdowns.hasNext()) {
            Map.Entry<UUID, KnockdownState> entry = knockdowns.next();
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(entry.getKey());
            if (player == null || !player.isAlive()) {
                knockdowns.remove();
            } else if (player.getServerWorld() == world) {
                KnockdownState state = entry.getValue();
                if (now >= state.untilTick()) {
                    player.setSwimming(state.wasSwimming() && player.isTouchingWater());
                    knockdowns.remove();
                } else {
                    player.setSwimming(true);
                }
            }
        }

        if (now % 20L != 0L) return;

        ChestOwnershipState ownership = ChestOwnershipState.get(world);
        for (Map.Entry<BlockPos, UUID> owned : ownership.getOwnedChests().entrySet()) {
            BlockPos pos = owned.getKey();
            ServerPlayerEntity owner = world.getServer().getPlayerManager().getPlayer(owned.getValue());
            if (owner == null || RoofEventSystem.isVanillaPlayer(owner) || RoofEventSystem.isLockedOnRoof(owner)
                    || SchoolEventSystem.isLocked(owner)
                    || ShameEventSystem.isQueuedOrActive(owner.getUuid())) {
                ACTIVE_THIEVES.entrySet().removeIf(entry -> {
                    if (!entry.getValue().pos.equals(pos)) return false;
                    var thief = world.getEntity(entry.getKey());
                    if (thief instanceof MobEntity mob) mob.getNavigation().stop();
                    return true;
                });
                continue;
            }
            if (!isChest(world, pos)) {
                ownership.remove(pos);
                continue;
            }

            List<MobEntity> mobs = world.getEntitiesByClass(
                MobEntity.class, new Box(pos).expand(12.0),
                mob -> mob.isAlive() && !mob.isRemoved()
                    && !(mob instanceof SchoolNpcEntity)
                    && mob.getMainHandStack().isEmpty()
                    && now >= NEXT_THEFT.getOrDefault(mob.getUuid(), 0L)
            );

            for (MobEntity mob : mobs) {
                TargetChest current = ACTIVE_THIEVES.get(mob.getUuid());
                if (current == null) {
                    ACTIVE_THIEVES.put(mob.getUuid(), new TargetChest(pos.toImmutable()));
                    current = ACTIVE_THIEVES.get(mob.getUuid());
                }
                if (!current.pos.equals(pos)) continue;

                mob.getNavigation().startMovingTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0.9);
                if (mob.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 4.0) {
                    stealOne(world, mob, pos);
                    ACTIVE_THIEVES.remove(mob.getUuid());
                    NEXT_THEFT.put(mob.getUuid(), now + THEFT_COOLDOWN);
                }
            }
        }
    }

    private static void stealOne(ServerWorld world, MobEntity mob, BlockPos pos) {
        if (!(world.getBlockEntity(pos) instanceof ChestBlockEntity chest)) return;

        List<Integer> occupied = new ArrayList<>();
        for (int slot = 0; slot < chest.size(); slot++) {
            if (!chest.getStack(slot).isEmpty()) occupied.add(slot);
        }
        if (occupied.isEmpty()) return;

        int slot = occupied.get(Random.create().nextInt(occupied.size()));
        ItemStack stolen = chest.removeStack(slot, 1);
        chest.markDirty();
        if (stolen.isEmpty()) return;

        mob.setStackInHand(Hand.MAIN_HAND, stolen);
        mob.getNavigation().stop();
    }

    private static void claimChestAndNeighbors(ServerWorld world, BlockPos pos, UUID owner) {
        Block chestBlock = world.getBlockState(pos).getBlock();
        ChestOwnershipState ownership = ChestOwnershipState.get(world);
        ownership.claim(pos, owner);

        for (Direction direction : new Direction[] {
                Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST }) {
            BlockPos neighbor = pos.offset(direction);
            if (world.getBlockState(neighbor).getBlock() == chestBlock) {
                ownership.claim(neighbor, owner);
            }
        }
    }

    private static boolean isChest(ServerWorld world, BlockPos pos) {
        Block block = world.getBlockState(pos).getBlock();
        return block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST;
    }

    private record PendingChest(ServerWorld world, BlockPos pos, UUID owner) {}
    private record TargetChest(BlockPos pos) {}
    private record KnockdownState(long untilTick, boolean wasSwimming) {}
}
