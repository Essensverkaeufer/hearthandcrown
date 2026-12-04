package com.hearthandcrown.api.stub;

import com.hearthandcrown.api.IBuildingRegistry;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Fallback stub for {@link IBuildingRegistry} when the building module is not registered.
 */
public class StubBuildingRegistry implements IBuildingRegistry {

    @Override
    public List<RoomInstance> getRooms(UUID villageId, RoomType type) {
        return Collections.emptyList();
    }

    @Override
    public Optional<RoomInstance> findAvailableWorkplace(UUID villageId, ProfessionType job) {
        return Optional.empty();
    }

    @Override
    public Optional<BlockPos> findNearestWarehouse(UUID villageId, BlockPos from) {
        return Optional.empty();
    }
}
