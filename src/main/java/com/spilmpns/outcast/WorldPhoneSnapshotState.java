package com.spilmpns.outcast;

import com.mojang.serialization.Dynamic;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Durable inventory snapshots for the rooftop phone transformation.
 * Snapshots are written before phones are removed and cleared only after
 * the player's final global choice has been applied.
 */
public final class WorldPhoneSnapshotState extends PersistentState {
    private static final String STATE_ID = "outcast_roof_phone_snapshots";
    private static final Type<WorldPhoneSnapshotState> TYPE = new Type<>(
        WorldPhoneSnapshotState::new, WorldPhoneSnapshotState::fromNbt, null
    );

    private final Map<UUID, List<Snapshot>> snapshots = new HashMap<>();

    public static WorldPhoneSnapshotState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, STATE_ID);
    }

    public void save(UUID playerId, List<Snapshot> entries) {
        snapshots.put(playerId, new ArrayList<>(entries));
        markDirty();
    }

    public List<Snapshot> get(UUID playerId) {
        List<Snapshot> entries = snapshots.get(playerId);
        return entries == null ? List.of() : new ArrayList<>(entries);
    }

    public void remove(UUID playerId) {
        if (snapshots.remove(playerId) != null) markDirty();
    }

    private static WorldPhoneSnapshotState fromNbt(NbtCompound nbt,
            RegistryWrapper.WrapperLookup registries) {
        WorldPhoneSnapshotState state = new WorldPhoneSnapshotState();
        NbtList players = nbt.getList("players", NbtElement.COMPOUND_TYPE);
        var ops = RegistryOps.of(NbtOps.INSTANCE, registries);
        for (int i = 0; i < players.size(); i++) {
            NbtCompound player = players.getCompound(i);
            UUID id = player.getUuid("uuid");
            NbtList items = player.getList("items", NbtElement.COMPOUND_TYPE);
            List<Snapshot> saved = new ArrayList<>();
            for (int j = 0; j < items.size(); j++) {
                NbtCompound item = items.getCompound(j);
                NbtElement encoded = item.get("stack");
                if (encoded == null) continue;
                ItemStack stack = ItemStack.CODEC.parse(ops, encoded).result().orElse(ItemStack.EMPTY);
                if (!stack.isEmpty()) saved.add(new Snapshot(item.getInt("slot"), stack));
            }
            if (!saved.isEmpty()) state.snapshots.put(id, saved);
        }
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtList players = new NbtList();
        var ops = RegistryOps.of(NbtOps.INSTANCE, registries);
        for (var entry : snapshots.entrySet()) {
            NbtCompound player = new NbtCompound();
            player.putUuid("uuid", entry.getKey());
            NbtList items = new NbtList();
            for (Snapshot snapshot : entry.getValue()) {
                NbtCompound item = new NbtCompound();
                item.putInt("slot", snapshot.slot());
                NbtElement encoded = ItemStack.CODEC.encodeStart(ops, snapshot.stack())
                    .result().orElse(null);
                if (encoded != null) {
                    item.put("stack", encoded);
                    items.add(item);
                }
            }
            player.put("items", items);
            players.add(player);
        }
        nbt.put("players", players);
        return nbt;
    }

    public record Snapshot(int slot, ItemStack stack) {
        public Snapshot {
            stack = stack.copy();
        }
    }
}
