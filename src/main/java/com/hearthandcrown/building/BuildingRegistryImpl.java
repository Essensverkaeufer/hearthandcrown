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
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory runtime registry of validated rooms per village, backed by RoomSignBlockEntities.
 */
public class BuildingRegistryImpl implements IBuildingRegistry {

    private final Map<UUID, Map<UUID, RoomInstance>> roomsByVillage = new ConcurrentHashMap<>();

    public void registerOrUpdate(RoomInstance room) {
        roomsByVillage
                .computeIfAbsent(room.villageId(), k -> new ConcurrentHashMap<>())
                .put(room.roomId(), room);
    }

    public void remove(UUID villageId, UUID roomId) {
        Map<UUID, RoomInstance> map = roomsByVillage.get(villageId);
        if (map != null) {
            map.remove(roomId);
        }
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
        RoomType targetType = mapProfessionToRoom(job);
        if (targetType == null) {
            return Optional.empty();
        }
        List<RoomInstance> rooms = getRooms(villageId, targetType);
        return rooms.isEmpty() ? Optional.empty() : Optional.of(rooms.getFirst());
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

    private static RoomType mapProfessionToRoom(ProfessionType job) {
        return switch (job) {
            case BAKER -> RoomType.BAKERY;
            case MILLER -> RoomType.MILL;
            case BLACKSMITH -> RoomType.SMITHY;
            case BREWER, CHEF -> RoomType.TAVERN;
            case APOTHECARY -> RoomType.APOTHECARY;
            case MERCHANT -> RoomType.MARKET;
            case GUARD, ARCHER, KNIGHT -> RoomType.BARRACKS;
            case HAULER -> RoomType.WAREHOUSE;
            case NOBLE_STEWARD -> RoomType.TOWN_HALL;
            default -> null;
        };
    }
}
