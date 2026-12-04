package com.hearthandcrown.building;

import com.hearthandcrown.api.IBuildingRegistry;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory runtime registry of validated rooms, warehouses, and villager home/workplace claims.
 */
public class BuildingRegistryImpl implements IBuildingRegistry {

    private final Map<UUID, Map<UUID, RoomInstance>> roomsByVillage = new ConcurrentHashMap<>();
    private final Map<UUID, RoomInstance> roomsById = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> homeClaims = new ConcurrentHashMap<>();
    private final Map<UUID, BlockPos> bedPositions = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> workplaceClaims = new ConcurrentHashMap<>();

    public void registerOrUpdate(RoomInstance room) {
        roomsByVillage
                .computeIfAbsent(room.villageId(), k -> new ConcurrentHashMap<>())
                .put(room.roomId(), room);
        roomsById.put(room.roomId(), room);
        if (!room.valid()) {
            dropClaimsForRoom(room.roomId());
        }
    }

    public void remove(UUID villageId, UUID roomId) {
        Map<UUID, RoomInstance> map = roomsByVillage.get(villageId);
        if (map != null) {
            map.remove(roomId);
        }
        roomsById.remove(roomId);
        dropClaimsForRoom(roomId);
    }

    private void dropClaimsForRoom(UUID roomId) {
        homeClaims.entrySet().removeIf(e -> {
            if (e.getValue().equals(roomId)) {
                bedPositions.remove(e.getKey());
                return true;
            }
            return false;
        });
        workplaceClaims.entrySet().removeIf(e -> e.getValue().equals(roomId));
    }

    @Override
    public List<RoomInstance> getRooms(UUID villageId, RoomType type) {
        Map<UUID, RoomInstance> map = roomsByVillage.get(villageId);
        if (map == null || map.isEmpty()) {
            return Collections.emptyList();
        }
        List<RoomInstance> result = new ArrayList<>();
        for (RoomInstance room : map.values()) {
            if (room.valid() && room.type() == type) {
                result.add(room);
            }
        }
        return result;
    }

    @Override
    public Optional<RoomInstance> findAvailableWorkplace(UUID villageId, ProfessionType job) {
        Optional<RoomType> targetType = job.workplace();
        if (targetType.isEmpty()) {
            return Optional.empty();
        }
        for (RoomInstance room : getRooms(villageId, targetType.get())) {
            if (countOccupants(workplaceClaims, room.roomId()) < room.capacity()) {
                return Optional.of(room);
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<BlockPos> findNearestWarehouse(UUID villageId, BlockPos from) {
        List<RoomInstance> warehouses = getRooms(villageId, RoomType.WAREHOUSE);
        RoomInstance best = null;
        double bestDist = Double.MAX_VALUE;
        for (RoomInstance wh : warehouses) {
            double d = wh.signPos().distSqr(from);
            if (d < bestDist) {
                bestDist = d;
                best = wh;
            }
        }
        return best == null ? Optional.empty() : Optional.of(best.signPos());
    }

    @Override
    public Optional<BlockPos> claimBed(UUID villageId, UUID villagerId) {
        if (homeClaims.containsKey(villagerId)) {
            return Optional.ofNullable(bedPositions.get(villagerId));
        }
        Set<RoomType> houseTypes = Set.of(
                RoomType.HOUSE_TIER_1, RoomType.HOUSE_TIER_2, RoomType.HOUSE_TIER_3, RoomType.MANOR);
        Map<UUID, RoomInstance> map = roomsByVillage.get(villageId);
        if (map == null) {
            return Optional.empty();
        }
        for (RoomInstance room : map.values()) {
            if (room.valid() && houseTypes.contains(room.type())
                    && countOccupants(homeClaims, room.roomId()) < room.capacity()) {
                return claimBedInRoom(villageId, villagerId, room.roomId());
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<BlockPos> claimBedInRoom(UUID villageId, UUID villagerId, UUID roomId) {
        RoomInstance room = roomsById.get(roomId);
        if (room == null || !room.valid() || !room.villageId().equals(villageId)) {
            return Optional.empty();
        }
        if (countOccupants(homeClaims, roomId) >= room.capacity() && !roomId.equals(homeClaims.get(villagerId))) {
            return Optional.empty();
        }
        homeClaims.put(villagerId, roomId);
        BlockPos pos = room.signPos();
        bedPositions.put(villagerId, pos);
        return Optional.of(pos);
    }

    @Override
    public Optional<RoomInstance> claimWorkplace(UUID villageId, UUID villagerId, ProfessionType job) {
        Optional<RoomInstance> available = findAvailableWorkplace(villageId, job);
        if (available.isEmpty()) {
            return Optional.empty();
        }
        RoomInstance room = available.get();
        workplaceClaims.put(villagerId, room.roomId());
        return Optional.of(room);
    }

    @Override
    public void releaseClaims(UUID villagerId) {
        homeClaims.remove(villagerId);
        bedPositions.remove(villagerId);
        workplaceClaims.remove(villagerId);
    }

    @Override
    public Optional<RoomInstance> getHome(UUID villagerId) {
        UUID roomId = homeClaims.get(villagerId);
        return roomId == null ? Optional.empty() : Optional.ofNullable(roomsById.get(roomId));
    }

    @Override
    public Optional<RoomInstance> getWorkplace(UUID villagerId) {
        UUID roomId = workplaceClaims.get(villagerId);
        return roomId == null ? Optional.empty() : Optional.ofNullable(roomsById.get(roomId));
    }

    private static long countOccupants(Map<UUID, UUID> claims, UUID roomId) {
        return claims.values().stream().filter(id -> id.equals(roomId)).count();
    }
}
