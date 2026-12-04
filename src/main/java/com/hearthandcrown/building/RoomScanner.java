package com.hearthandcrown.building;

import com.hearthandcrown.api.event.RoomValidatedEvent;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

/**
 * Flood-fills from a Requirement Sign to verify room enclosure, roof, floor area, and required blocks.
 */
public final class RoomScanner {
    private static final int MAX_SCAN_BLOCKS = 400;
    private static final int ROOF_CHECK_HEIGHT = 8;

    private RoomScanner() {
    }

    public record ScanResult(RoomInstance instance, List<String> missingRequirements) {
        public boolean isValid() {
            return instance.valid() && missingRequirements.isEmpty();
        }
    }

    public static ScanResult scanRoom(ServerLevel level, UUID villageId, UUID roomId, RoomType type, BlockPos signPos) {
        RoomRequirements reqs = RoomRequirements.forType(type);
        Set<BlockPos> visitedFloor = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();

        BlockPos start = signPos;
        queue.add(start);
        visitedFloor.add(start);

        int minX = start.getX(), minY = start.getY(), minZ = start.getZ();
        int maxX = start.getX(), maxY = start.getY(), maxZ = start.getZ();
        boolean escaped = false;

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            if (visitedFloor.size() > MAX_SCAN_BLOCKS) {
                escaped = true;
                break;
            }

            minX = Math.min(minX, current.getX());
            minY = Math.min(minY, current.getY());
            minZ = Math.min(minZ, current.getZ());
            maxX = Math.max(maxX, current.getX());
            maxY = Math.max(maxY, current.getY());
            maxZ = Math.max(maxZ, current.getZ());

            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos next = current.relative(dir);
                if (visitedFloor.contains(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (!state.blocksMotion() || state.getCollisionShape(level, next).isEmpty()) {
                    visitedFloor.add(next);
                    queue.add(next);
                }
            }
        }

        List<String> missing = new ArrayList<>();
        if (escaped) {
            missing.add("Room is not enclosed (walls/door missing or too large)");
        }
        int area = visitedFloor.size();
        if (area < reqs.minFloorArea()) {
            missing.add("Floor area too small (" + area + "/" + reqs.minFloorArea() + ")");
        }

        // Check roof coverage over sampled interior tiles
        int unroofed = 0;
        for (BlockPos p : visitedFloor) {
            boolean hasRoof = false;
            for (int dy = 1; dy <= ROOF_CHECK_HEIGHT; dy++) {
                if (level.getBlockState(p.above(dy)).blocksMotion()) {
                    hasRoof = true;
                    break;
                }
            }
            if (!hasRoof) {
                unroofed++;
            }
        }
        if (unroofed > Math.max(2, area / 6)) {
            missing.add("Missing roof");
        }

        // Check required blocks inside bounding volume (including walls/floor)
        int[] counts = new int[reqs.requiredBlocks().size()];
        for (BlockPos p : BlockPos.betweenClosed(minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + 3, maxZ + 1)) {
            BlockState state = level.getBlockState(p);
            for (int i = 0; i < reqs.requiredBlocks().size(); i++) {
                if (reqs.requiredBlocks().get(i).matcher().test(state)) {
                    counts[i]++;
                }
            }
        }
        for (int i = 0; i < reqs.requiredBlocks().size(); i++) {
            RoomRequirements.BlockRequirement req = reqs.requiredBlocks().get(i);
            if (counts[i] < req.count()) {
                missing.add("Needs " + req.count() + "x " + req.label() + " (found " + counts[i] + ")");
            }
        }

        boolean valid = missing.isEmpty();
        RoomInstance instance = new RoomInstance(
                roomId,
                villageId,
                type,
                signPos.immutable(),
                new BlockPos(minX, minY, minZ),
                new BlockPos(maxX, maxY + 2, maxZ),
                reqs.baseTierScore(),
                reqs.defaultCapacity(),
                valid
        );

        NeoForge.EVENT_BUS.post(new RoomValidatedEvent(villageId, instance, valid));
        return new ScanResult(instance, missing);
    }
}
