package com.hearthandcrown.building;

import com.hearthandcrown.api.IBuildingRegistry;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Real {@link IBuildingRegistry} implementation backed by {@link BuildingSavedData} for persistence.
 */
public class BuildingRegistryImpl implements IBuildingRegistry {
    private static final Set<RoomType> HOUSE_TYPES = Set.of(
            RoomType.HOUSE_TIER_1, RoomType.HOUSE_TIER_2, RoomType.HOUSE_TIER_3, RoomType.MANOR);

    private final Map<UUID, RoomInstance> fallbackRooms = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> fallbackHomes = new ConcurrentHashMap<>();
    private final Map<UUID, BlockPos> fallbackBeds = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> fallbackWorkplaces = new ConcurrentHashMap<>();

    private Map<UUID, RoomInstance> rooms() {
        return BuildingSavedData.getCurrent().map(d -> d.roomsById).orElse(fallbackRooms);
    }

    private Map<UUID, UUID> homeClaims() {
        return BuildingSavedData.getCurrent().map(d -> d.homeClaims).orElse(fallbackHomes);
    }

    private Map<UUID, BlockPos> bedPositions() {
        return BuildingSavedData.getCurrent().map(d -> d.bedPositions).orElse(fallbackBeds);
    }

    private Map<UUID, UUID> workplaceClaims() {
        return BuildingSavedData.getCurrent().map(d -> d.workplaceClaims).orElse(fallbackWorkplaces);
    }

    private void markDirty() {
        BuildingSavedData.getCurrent().ifPresent(BuildingSavedData::markUpdated);
    }

    public void registerOrUpdate(RoomInstance room) {
        rooms().put(room.roomId(), room);
        if (!room.valid()) {
            dropClaimsForRoom(room.roomId());
        }
        markDirty();
    }

    public void remove(UUID villageId, UUID roomId) {
        rooms().remove(roomId);
        dropClaimsForRoom(roomId);
        markDirty();
    }

    private void dropClaimsForRoom(UUID roomId) {
        Map<UUID, UUID> homes = homeClaims();
        Map<UUID, BlockPos> beds = bedPositions();
        homes.entrySet().removeIf(e -> {
            if (e.getValue().equals(roomId)) {
                beds.remove(e.getKey());
                return true;
            }
            return false;
        });
        workplaceClaims().entrySet().removeIf(e -> e.getValue().equals(roomId));
    }

    @Override
    public List<RoomInstance> getRooms(UUID villageId, RoomType type) {
        List<RoomInstance> result = new ArrayList<>();
        for (RoomInstance room : rooms().values()) {
            if (room.valid() && room.villageId().equals(villageId) && room.type() == type) {
                result.add(room);
            }
        }
        return result;
    }

    /** Returns all registered rooms for a village, including invalid ones, for RTS outline display. */
    public List<RoomInstance> getAllRooms(UUID villageId) {
        List<RoomInstance> result = new ArrayList<>();
        for (RoomInstance room : rooms().values()) {
            if (room.villageId().equals(villageId)) {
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
        Map<UUID, UUID> works = workplaceClaims();
        for (RoomInstance room : getRooms(villageId, targetType.get())) {
            if (countOccupants(works, room.roomId()) < room.capacity()) {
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
        Map<UUID, UUID> homes = homeClaims();
        if (homes.containsKey(villagerId)) {
            return Optional.ofNullable(bedPositions().get(villagerId));
        }
        for (RoomInstance room : rooms().values()) {
            if (room.valid() && room.villageId().equals(villageId) && HOUSE_TYPES.contains(room.type())
                    && countOccupants(homes, room.roomId()) < room.capacity()) {
                return claimBedInRoom(villageId, villagerId, room.roomId());
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<BlockPos> claimBedInRoom(UUID villageId, UUID villagerId, UUID roomId) {
        RoomInstance room = rooms().get(roomId);
        if (room == null || !room.valid() || !room.villageId().equals(villageId)) {
            return Optional.empty();
        }
        Map<UUID, UUID> homes = homeClaims();
        if (countOccupants(homes, roomId) >= room.capacity() && !roomId.equals(homes.get(villagerId))) {
            return Optional.empty();
        }
        BlockPos bedPos = findUnclaimedBedInRoom(room, villagerId).orElse(room.signPos());
        homes.put(villagerId, roomId);
        bedPositions().put(villagerId, bedPos);
        markDirty();
        return Optional.of(bedPos);
    }

    private Optional<BlockPos> findUnclaimedBedInRoom(RoomInstance room, UUID villagerId) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Optional.empty();
        }
        ServerLevel level = server.overworld();
        Set<BlockPos> claimed = new HashSet<>(bedPositions().values());
        claimed.remove(bedPositions().get(villagerId));

        BlockPos min = room.minCorner();
        BlockPos max = room.maxCorner();
        for (BlockPos p : BlockPos.betweenClosed(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ())) {
            BlockState state = level.getBlockState(p);
            if (state.is(BlockTags.BEDS)
                    && (!state.hasProperty(BedBlock.PART) || state.getValue(BedBlock.PART) == BedPart.HEAD)
                    && !claimed.contains(p)) {
                return Optional.of(p.immutable());
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<RoomInstance> claimWorkplace(UUID villageId, UUID villagerId, ProfessionType job) {
        Optional<RoomInstance> available = findAvailableWorkplace(villageId, job);
        if (available.isEmpty()) {
            return Optional.empty();
        }
        RoomInstance room = available.get();
        workplaceClaims().put(villagerId, room.roomId());
        markDirty();
        return Optional.of(room);
    }

    @Override
    public void releaseClaims(UUID villagerId) {
        homeClaims().remove(villagerId);
        bedPositions().remove(villagerId);
        workplaceClaims().remove(villagerId);
        markDirty();
    }

    @Override
    public Optional<RoomInstance> getHome(UUID villagerId) {
        UUID roomId = homeClaims().get(villagerId);
        return roomId == null ? Optional.empty() : Optional.ofNullable(rooms().get(roomId));
    }

    @Override
    public Optional<RoomInstance> getWorkplace(UUID villagerId) {
        UUID roomId = workplaceClaims().get(villagerId);
        return roomId == null ? Optional.empty() : Optional.ofNullable(rooms().get(roomId));
    }

    private static long countOccupants(Map<UUID, UUID> claims, UUID roomId) {
        return claims.values().stream().filter(id -> id.equals(roomId)).count();
    }
}
