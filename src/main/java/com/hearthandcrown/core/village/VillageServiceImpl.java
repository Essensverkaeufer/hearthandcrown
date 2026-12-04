package com.hearthandcrown.core.village;

import com.hearthandcrown.api.IVillageService;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.api.model.VillageRole;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

public class VillageServiceImpl implements IVillageService {

    @Override
    public Optional<VillageData> getVillage(ServerLevel level, UUID villageId) {
        return VillageSavedData.get(level).getVillage(villageId);
    }

    @Override
    public Optional<VillageData> getNearestVillage(ServerLevel level, BlockPos pos, int maxRadiusBlocks) {
        return VillageSavedData.get(level).findNearest(pos, maxRadiusBlocks);
    }

    @Override
    public boolean isMember(ServerLevel level, Player player, UUID villageId) {
        return getVillage(level, villageId)
                .map(v -> v.memberPlayerIds().contains(player.getUUID()))
                .orElse(false);
    }

    @Override
    public VillageRole getRole(ServerLevel level, Player player, UUID villageId) {
        return VillageSavedData.get(level).getRole(villageId, player.getUUID());
    }
}
