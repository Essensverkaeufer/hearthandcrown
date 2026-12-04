package com.hearthandcrown.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/**
 * World simulation state other modules may react to (#99): illness and fires.
 * Provided by {@code worldsim/}; {@link HearthServices#worldSimOrStub()} never returns null.
 */
public interface IWorldSimService {

    /** True while the villager has an untreated illness. */
    boolean isSick(UUID villager);

    /** Cures the villager (clears slowness and the illness mood). Returns false if they weren't sick. */
    boolean cure(ServerLevel level, UUID villager);

    /** True if a fire belonging to a village disaster burns within {@code radius} blocks of {@code pos}. */
    boolean isFireNear(ServerLevel level, BlockPos pos, int radius);
}
