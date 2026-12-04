package com.hearthandcrown.api.model;

import net.minecraft.core.BlockPos;

import java.util.UUID;

/**
 * Validated functional room registered via a Requirement Sign.
 */
public record RoomInstance(
        UUID roomId,
        UUID villageId,
        RoomType type,
        BlockPos signPos,
        BlockPos minCorner,
        BlockPos maxCorner,
        int tierScore,
        int capacity,
        boolean valid
) {
}
