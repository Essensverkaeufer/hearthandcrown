package com.hearthandcrown.api.model;

import net.minecraft.core.BlockPos;

import java.util.Set;
import java.util.UUID;

/**
 * Immutable snapshot / shared view of a village's core state.
 */
public record VillageData(
        UUID villageId,
        String name,
        BlockPos centerPos,
        Set<UUID> memberPlayerIds,
        int treasuryEmeralds,
        int prestige
) {
}
