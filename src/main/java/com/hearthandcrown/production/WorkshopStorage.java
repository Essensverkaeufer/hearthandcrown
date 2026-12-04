package com.hearthandcrown.production;

import com.hearthandcrown.api.model.RoomInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Storage convention shared by workshop crafting and physical haulers. */
public final class WorkshopStorage {
    private WorkshopStorage() {}

    public record Ports(ChestBlockEntity input, ChestBlockEntity output) {}

    public static Optional<Ports> ports(ServerLevel level, RoomInstance room) {
        var chests = chests(level, room);
        return chests.size() < 2 ? Optional.empty() : Optional.of(new Ports(chests.get(0), chests.get(1)));
    }

    public static List<ChestBlockEntity> chests(ServerLevel level, RoomInstance room) {
        if (!room.valid()) {
            return List.of();
        }
        BlockPos min = room.minCorner();
        BlockPos max = room.maxCorner();
        List<ChestBlockEntity> chests = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(min.getX()); x <= SectionPos.blockToSectionCoord(max.getX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(min.getZ()); z <= SectionPos.blockToSectionCoord(max.getZ()); z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    chunk.getBlockEntities().forEach((pos, entity) -> {
                        if (entity instanceof ChestBlockEntity chest
                                && chest.getBlockState().getOptionalValue(ChestBlock.TYPE).orElse(ChestType.SINGLE)
                                == ChestType.SINGLE && pos.getX() >= min.getX()
                                && pos.getX() <= max.getX() && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ()) {
                            chests.add(chest);
                        }
                    });
                }
            }
        }
        chests.sort(Comparator.comparingDouble((ChestBlockEntity chest) -> chest.getBlockPos().distSqr(room.signPos()))
                .thenComparingLong(chest -> chest.getBlockPos().asLong()));
        return List.copyOf(chests);
    }
}
