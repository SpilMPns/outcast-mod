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

public final class CropOwnershipState extends PersistentState {
    private static final String STATE_ID = "outcast_crop_ownership";
    private static final Type<CropOwnershipState> TYPE = new Type<>(
        CropOwnershipState::new,
        CropOwnershipState::fromNbt,
        null
    );

    private final Map<BlockPos, UUID> owners = new HashMap<>();

    public static CropOwnershipState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, STATE_ID);
    }

    public void claim(BlockPos pos, UUID owner) {
        owners.put(pos.toImmutable(), owner);
        markDirty();
    }

    public void remove(BlockPos pos) {
        if (owners.remove(pos) != null) {
            markDirty();
        }
    }

    public Map<BlockPos, UUID> getOwnedCrops() {
        return Map.copyOf(owners);
    }

    private static CropOwnershipState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        CropOwnershipState state = new CropOwnershipState();
        NbtList crops = nbt.getList("crops", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < crops.size(); i++) {
            NbtCompound entry = crops.getCompound(i);
            try {
                state.owners.put(BlockPos.fromLong(entry.getLong("pos")), UUID.fromString(entry.getString("owner")));
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed ownership entries rather than preventing the world from loading.
            }
        }
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtList crops = new NbtList();
        for (Map.Entry<BlockPos, UUID> entry : owners.entrySet()) {
            NbtCompound crop = new NbtCompound();
            crop.putLong("pos", entry.getKey().asLong());
            crop.putString("owner", entry.getValue().toString());
            crops.add(crop);
        }
        nbt.put("crops", crops);
        return nbt;
    }
}