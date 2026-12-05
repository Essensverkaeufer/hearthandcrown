package com.hearthandcrown.api;

import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.api.model.VillageRole;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * Core service for querying villages and co-op charter membership.
 */
public interface IVillageService {

    Optional<VillageData> getVillage(ServerLevel level, UUID villageId);

    Optional<VillageData> getNearestVillage(ServerLevel level, BlockPos pos, int maxRadiusBlocks);

    boolean isMember(ServerLevel level, Player player, UUID villageId);

    /**
     * Returns the player's co-op role in the given village.
     */
    default VillageRole getRole(ServerLevel level, Player player, UUID villageId) {
        return isMember(level, player, villageId) ? VillageRole.MEMBER : VillageRole.NONE;
    }
}
