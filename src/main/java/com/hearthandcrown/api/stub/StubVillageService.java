package com.hearthandcrown.api.stub;

import com.hearthandcrown.api.IVillageService;
import com.hearthandcrown.api.model.VillageData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * Fallback stub for {@link IVillageService} when the core implementation is not registered.
 */
public class StubVillageService implements IVillageService {

    @Override
    public Optional<VillageData> getVillage(ServerLevel level, UUID villageId) {
        return Optional.empty();
    }

    @Override
    public Optional<VillageData> getNearestVillage(ServerLevel level, BlockPos pos, int maxRadiusBlocks) {
        return Optional.empty();
    }

    @Override
    public boolean isMember(ServerLevel level, Player player, UUID villageId) {
        return false;
    }
}
