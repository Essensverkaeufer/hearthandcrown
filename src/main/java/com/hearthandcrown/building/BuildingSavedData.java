package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * World-persisted storage for validated rooms and villager home/workplace claims.
 */
public class BuildingSavedData extends SavedData {
    private static final String DATA_NAME = "hearthandcrown_buildings";

    final Map<UUID, RoomInstance> roomsById = new HashMap<>();
    final Map<UUID, UUID> homeClaims = new HashMap<>();
    final Map<UUID, BlockPos> bedPositions = new HashMap<>();
    final Map<UUID, UUID> workplaceClaims = new HashMap<>();

    public static Optional<BuildingSavedData> getCurrent() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Optional.empty();
        }
        return Optional.of(get(server.overworld()));
    }

    public static BuildingSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(BuildingSavedData::new, BuildingSavedData::load),
                DATA_NAME
        );
    }

    public void putRoom(RoomInstance room) {
        roomsById.put(room.roomId(), room);
        setDirty();
    }

    public void removeRoom(UUID roomId) {
        if (roomsById.remove(roomId) != null) {
            setDirty();
        }
    }

    public void markUpdated() {
        setDirty();
    }

    public int countOccupants(UUID roomId) {
        int count = 0;
        for (UUID claimed : homeClaims.values()) {
            if (roomId.equals(claimed)) count++;
        }
        for (UUID claimed : workplaceClaims.values()) {
            if (roomId.equals(claimed)) count++;
        }
        return count;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        SavedDataMigration.writeVersion(tag, 1);
        ListTag roomsTag = new ListTag();
        for (RoomInstance r : roomsById.values()) {
            CompoundTag rt = new CompoundTag();
            rt.putUUID("RoomId", r.roomId());
            rt.putUUID("VillageId", r.villageId());
            rt.putString("Type", r.type().name());
            rt.put("SignPos", NbtUtils.writeBlockPos(r.signPos()));
            rt.put("Min", NbtUtils.writeBlockPos(r.minCorner()));
            rt.put("Max", NbtUtils.writeBlockPos(r.maxCorner()));
            rt.putInt("Tier", r.tierScore());
            rt.putInt("Capacity", r.capacity());
            rt.putBoolean("Valid", r.valid());
            roomsTag.add(rt);
        }
        tag.put("Rooms", roomsTag);

        ListTag homesTag = new ListTag();
        for (Map.Entry<UUID, UUID> entry : homeClaims.entrySet()) {
            CompoundTag ht = new CompoundTag();
            ht.putUUID("VillagerId", entry.getKey());
            ht.putUUID("RoomId", entry.getValue());
            BlockPos bed = bedPositions.get(entry.getKey());
            if (bed != null) {
                ht.put("BedPos", NbtUtils.writeBlockPos(bed));
            }
            homesTag.add(ht);
        }
        tag.put("HomeClaims", homesTag);

        ListTag workTag = new ListTag();
        for (Map.Entry<UUID, UUID> entry : workplaceClaims.entrySet()) {
            CompoundTag wt = new CompoundTag();
            wt.putUUID("VillagerId", entry.getKey());
            wt.putUUID("RoomId", entry.getValue());
            workTag.add(wt);
        }
        tag.put("WorkplaceClaims", workTag);
        return tag;
    }

    private static BuildingSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        SavedDataMigration.migrate(tag, 1, Map.of());
        BuildingSavedData data = new BuildingSavedData();
        ListTag roomsTag = tag.getList("Rooms", Tag.TAG_COMPOUND);
        for (int i = 0; i < roomsTag.size(); i++) {
            CompoundTag rt = roomsTag.getCompound(i);
            RoomInstance r = new RoomInstance(
                    rt.getUUID("RoomId"),
                    rt.getUUID("VillageId"),
                    RoomType.valueOf(rt.getString("Type")),
                    NbtUtils.readBlockPos(rt, "SignPos").orElse(BlockPos.ZERO),
                    NbtUtils.readBlockPos(rt, "Min").orElse(BlockPos.ZERO),
                    NbtUtils.readBlockPos(rt, "Max").orElse(BlockPos.ZERO),
                    rt.getInt("Tier"),
                    rt.getInt("Capacity"),
                    rt.getBoolean("Valid")
            );
            data.roomsById.put(r.roomId(), r);
        }

        ListTag homesTag = tag.getList("HomeClaims", Tag.TAG_COMPOUND);
        for (int i = 0; i < homesTag.size(); i++) {
            CompoundTag ht = homesTag.getCompound(i);
            UUID villagerId = ht.getUUID("VillagerId");
            UUID roomId = ht.getUUID("RoomId");
            data.homeClaims.put(villagerId, roomId);
            NbtUtils.readBlockPos(ht, "BedPos").ifPresent(pos -> data.bedPositions.put(villagerId, pos));
        }

        ListTag workTag = tag.getList("WorkplaceClaims", Tag.TAG_COMPOUND);
        for (int i = 0; i < workTag.size(); i++) {
            CompoundTag wt = workTag.getCompound(i);
            data.workplaceClaims.put(wt.getUUID("VillagerId"), wt.getUUID("RoomId"));
        }
        return data;
    }

    public static BuildingSavedData fromNbt(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag, registries);
    }
}
