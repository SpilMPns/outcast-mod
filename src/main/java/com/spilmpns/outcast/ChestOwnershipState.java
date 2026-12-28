package com.spilmpns.outcast;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ChestOwnershipState extends PersistentState {
    private static final String STATE_ID = "outcast_chest_ownership";
    private static final Type<ChestOwnershipState> TYPE = new Type<>(
        ChestOwnershipState::new,
        ChestOwnershipState::fromNbt,
        null
    );

    private final Map<BlockPos, UUID> owners = new HashMap<>();

    public static ChestOwnershipState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, STATE_ID);
    }

    public void claim(BlockPos pos, UUID owner) {
        owners.put(pos.toImmutable(), owner);
        markDirty();
    }

    public void remove(BlockPos pos) {
        if (owners.remove(pos) != null) markDirty();
    }

    public boolean isOwned(BlockPos pos) {
        return owners.containsKey(pos);
    }

    public boolean isOwnedBy(BlockPos pos, UUID owner) {
        return owner.equals(owners.get(pos));
    }

    public Map<BlockPos, UUID> getOwnedChests() {
        return Map.copyOf(owners);
    }

    private static ChestOwnershipState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        ChestOwnershipState state = new ChestOwnershipState();
        NbtList list = nbt.getList("chests", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            try {
                state.owners.put(BlockPos.fromLong(entry.getLong("pos")),
                    UUID.fromString(entry.getString("owner")));
            } catch (IllegalArgumentException ignored) {
                // Ignore invalid ownership records.
            }
        }
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtList list = new NbtList();
        for (Map.Entry<BlockPos, UUID> entry : owners.entrySet()) {
            NbtCompound value = new NbtCompound();
            value.putLong("pos", entry.getKey().asLong());
            value.putString("owner", entry.getValue().toString());
            list.add(value);
        }
        nbt.put("chests", list);
        return nbt;
    }
}
