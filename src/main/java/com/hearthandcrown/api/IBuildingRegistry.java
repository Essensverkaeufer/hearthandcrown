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

    Optional<BlockPos> claimBed(UUID villageId, UUID villagerId);

    Optional<BlockPos> claimBedInRoom(UUID villageId, UUID villagerId, UUID roomId);

    Optional<RoomInstance> claimWorkplace(UUID villageId, UUID villagerId, ProfessionType job);

    void releaseClaims(UUID villagerId);

    Optional<RoomInstance> getHome(UUID villagerId);

    Optional<RoomInstance> getWorkplace(UUID villagerId);
}
