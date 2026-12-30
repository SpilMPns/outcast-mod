package com.spilmpns.outcast;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;

/** Stores the one-time rooftop phone decision for the entire world. */
public final class WorldPhoneChoiceState extends PersistentState {
    private static final String STATE_ID = "outcast_world_phone_choice";
    private static final Type<WorldPhoneChoiceState> TYPE = new Type<>(
        WorldPhoneChoiceState::new,
        WorldPhoneChoiceState::fromNbt,
        null
    );

    private boolean hasChoice;
    private boolean iphoneChosen;

    public static WorldPhoneChoiceState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, STATE_ID);
    }

    public Boolean getChoice() {
        return hasChoice ? Boolean.valueOf(iphoneChosen) : null;
    }

    public void setChoice(boolean chooseIphone) {
        hasChoice = true;
        iphoneChosen = chooseIphone;
        markDirty();
    }

    private static WorldPhoneChoiceState fromNbt(NbtCompound nbt,
                                                   RegistryWrapper.WrapperLookup registries) {
        WorldPhoneChoiceState state = new WorldPhoneChoiceState();
        state.hasChoice = nbt.getBoolean("has_choice");
        state.iphoneChosen = nbt.getBoolean("iphone_chosen");
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt,
                                RegistryWrapper.WrapperLookup registries) {
        nbt.putBoolean("has_choice", hasChoice);
        nbt.putBoolean("iphone_chosen", iphoneChosen);
        return nbt;
    }
}
