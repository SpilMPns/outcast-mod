package com.spilmpns.outcast;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

/** World-level school location so a new/returning player cannot generate a duplicate campus. */
public final class SchoolLocationState extends PersistentState {
    private static final String STATE_ID = "outcast_school_location";
    private static final Type<SchoolLocationState> TYPE = new Type<>(
        SchoolLocationState::new, SchoolLocationState::fromNbt, null
    );

    private boolean present;
    private String dimension = "";
    private int x;
    private int y;
    private int z;
    private boolean lessonCompleted;

    public static SchoolLocationState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, STATE_ID);
    }

    public Location getLocation() {
        return present ? new Location(dimension, new BlockPos(x, y, z)) : null;
    }

    public void setLocation(ServerWorld world, BlockPos origin) {
        present = true;
        dimension = world.getRegistryKey().getValue().toString();
        x = origin.getX();
        y = origin.getY();
        z = origin.getZ();
        markDirty();
    }

    public boolean isLessonCompleted() {
        return lessonCompleted;
    }

    public void setLessonCompleted() {
        if (!lessonCompleted) {
            lessonCompleted = true;
            markDirty();
        }
    }

    private static SchoolLocationState fromNbt(NbtCompound nbt,
            RegistryWrapper.WrapperLookup registries) {
        SchoolLocationState state = new SchoolLocationState();
        state.present = nbt.getBoolean("present");
        state.dimension = nbt.getString("dimension");
        state.x = nbt.getInt("x");
        state.y = nbt.getInt("y");
        state.z = nbt.getInt("z");
        state.lessonCompleted = nbt.getBoolean("lessonCompleted");
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        nbt.putBoolean("present", present);
        nbt.putString("dimension", dimension);
        nbt.putInt("x", x);
        nbt.putInt("y", y);
        nbt.putInt("z", z);
        nbt.putBoolean("lessonCompleted", lessonCompleted);
        return nbt;
    }

    public record Location(String dimension, BlockPos origin) {}
}
