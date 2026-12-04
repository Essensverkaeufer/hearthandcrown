package com.hearthandcrown.api;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Registry of validated rooms and warehouses for a village.
 */
public interface IBuildingRegistry {

    List<RoomInstance> getRooms(UUID villageId, RoomType type);

    Optional<RoomInstance> findAvailableWorkplace(UUID villageId, ProfessionType job);

    Optional<BlockPos> findNearestWarehouse(UUID villageId, BlockPos from);
}
