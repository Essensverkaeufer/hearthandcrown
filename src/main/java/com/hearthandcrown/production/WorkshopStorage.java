package com.hearthandcrown.production;

import com.hearthandcrown.api.model.RoomInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Storage convention shared by workshop crafting and physical haulers. */
public final class WorkshopStorage {
    private WorkshopStorage() {}

    public record Ports(Storage input, Storage output) {}

    public static Optional<Ports> ports(ServerLevel level, RoomInstance room) {
        var chests = chests(level, room);
        return chests.size() < 2 ? Optional.empty() : Optional.of(new Ports(chests.get(0), chests.get(1)));
    }

    /** Storage blocks in the room (single chests, barrels, modded item-handler storage), nearest to the sign first. */
    public static List<Storage> chests(ServerLevel level, RoomInstance room) {
        if (!room.valid()) {
            return List.of();
        }
        BlockPos min = room.minCorner();
        BlockPos max = room.maxCorner();
        List<Storage> chests = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(min.getX()); x <= SectionPos.blockToSectionCoord(max.getX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(min.getZ()); z <= SectionPos.blockToSectionCoord(max.getZ()); z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    chunk.getBlockEntities().forEach((pos, entity) -> {
                        if (pos.getX() >= min.getX() && pos.getX() <= max.getX() && pos.getY() >= min.getY()
                                && pos.getY() <= max.getY() && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ()) {
                            Storage storage = Storage.of(level, pos, entity);
                            if (storage != null) {
                                chests.add(storage);
                            }
                        }
                    });
                }
            }
        }
        chests.sort(Comparator.comparingDouble((Storage chest) -> chest.getBlockPos().distSqr(room.signPos()))
                .thenComparingLong(chest -> chest.getBlockPos().asLong()));
        return List.copyOf(chests);
    }
}
