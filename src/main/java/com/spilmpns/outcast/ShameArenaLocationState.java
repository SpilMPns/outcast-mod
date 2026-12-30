package com.spilmpns.outcast;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

/** World-level location for the shared shame plaza. */
public final class ShameArenaLocationState extends PersistentState {
    private static final String STATE_ID = "outcast_shame_arena_location";
    private static final Type<ShameArenaLocationState> TYPE = new Type<>(
        ShameArenaLocationState::new, ShameArenaLocationState::fromNbt, null
    );

    private boolean present;
    private String dimension = "";
    private int x;
    private int y;
    private int z;

    public static ShameArenaLocationState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, STATE_ID);
    }

    public Location getLocation(MinecraftServer server) {
        if (!present) return null;
        try {
            RegistryKey<net.minecraft.world.World> key = RegistryKey.of(
                RegistryKeys.WORLD, Identifier.of(dimension));
            ServerWorld world = server.getWorld(key);
            return world == null ? null : new Location(world, new BlockPos(x, y, z));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public void setLocation(ServerWorld world, BlockPos center) {
        present = true;
        dimension = world.getRegistryKey().getValue().toString();
        x = center.getX();
        y = center.getY();
        z = center.getZ();
        markDirty();
    }

    private static ShameArenaLocationState fromNbt(NbtCompound nbt,
            RegistryWrapper.WrapperLookup registries) {
        ShameArenaLocationState state = new ShameArenaLocationState();
        state.present = nbt.getBoolean("present");
        state.dimension = nbt.getString("dimension");
        state.x = nbt.getInt("x");
        state.y = nbt.getInt("y");
        state.z = nbt.getInt("z");
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        nbt.putBoolean("present", present);
        nbt.putString("dimension", dimension);
        nbt.putInt("x", x);
        nbt.putInt("y", y);
        nbt.putInt("z", z);
        return nbt;
    }

    public record Location(ServerWorld world, BlockPos center) {}
}
