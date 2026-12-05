package com.hearthandcrown.building;

import com.hearthandcrown.api.event.RoomValidatedEvent;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

/**
 * Validates enclosed rooms via flood-fill and outdoor zones via sign + marked area,
 * firing {@link RoomValidatedEvent} and rendering green/red particle outlines on inspection.
 */
public final class RoomScanner {
    private static final int MAX_SCAN_BLOCKS = 400;
    private static final int ROOF_CHECK_HEIGHT = 8;
    private static final DustParticleOptions INVALID_PARTICLE =
            new DustParticleOptions(new Vector3f(0.9f, 0.2f, 0.2f), 1.2f);

    private RoomScanner() {
    }

    public record ScanResult(RoomInstance instance, List<String> missingRequirements) {
        public boolean isValid() {
            return instance.valid() && missingRequirements.isEmpty();
        }
    }

    public record RoomSuggestion(RoomType suggestedType, List<String> missingBlocks) {
    }

    /**
     * Scores an enclosed space's contents against all enclosed {@link RoomType} requirements
     * and returns the closest matching type (if any required blocks are present).
     */
    public static Optional<RoomSuggestion> suggestRoomType(ServerLevel level, BlockPos signPos) {
        Set<BlockPos> visitedFloor = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(signPos);
        visitedFloor.add(signPos);

        int minX = signPos.getX(), minY = signPos.getY(), minZ = signPos.getZ();
        int maxX = signPos.getX(), maxY = signPos.getY(), maxZ = signPos.getZ();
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
                if (!visitedFloor.contains(next)) {
                    BlockState st = level.getBlockState(next);
                    if (!st.blocksMotion() || st.getCollisionShape(level, next).isEmpty()) {
                        visitedFloor.add(next);
                        queue.add(next);
                    }
                }
            }
        }
        if (escaped) {
            return Optional.empty();
        }

        List<BlockState> contents = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + 3, maxZ + 1)) {
            BlockState st = level.getBlockState(p);
            if (!st.isAir()) {
                contents.add(st);
            }
        }

        RoomType bestType = null;
        double bestScore = -1.0;
        List<String> bestMissing = List.of();
        int bestTier = Integer.MAX_VALUE;

        for (RoomType candidate : RoomType.values()) {
            if (candidate.isOutdoor()) {
                continue;
            }
            RoomRequirements reqs = RoomRequirementsManager.get(candidate);
            if (reqs.requiredBlocks().isEmpty()) {
                continue;
            }
            int matched = 0;
            int total = 0;
            List<String> missing = new ArrayList<>();
            for (RoomRequirements.BlockRequirement req : reqs.requiredBlocks()) {
                total += req.count();
                int found = 0;
                for (BlockState st : contents) {
                    if (req.matcher().test(st)) {
                        found++;
                    }
                }
                matched += Math.min(found, req.count());
                if (found < req.count()) {
                    missing.add((req.count() - found) + "x " + req.label());
                }
            }
            if (matched == 0 || total == 0) {
                continue;
            }
            double score = (double) matched / total;
            if (score > bestScore || (score == bestScore && reqs.baseTierScore() < bestTier)) {
                bestScore = score;
                bestType = candidate;
                bestMissing = List.copyOf(missing);
                bestTier = reqs.baseTierScore();
            }
        }
        return bestType == null ? Optional.empty() : Optional.of(new RoomSuggestion(bestType, bestMissing));
    }

    /**
     * For a valid house room (Tier 1..3), computes what is still missing inside its current bounds
     * to satisfy the next house tier.
     */
    public static Optional<String> missingForNextTier(ServerLevel level, RoomType currentType, RoomInstance validInstance) {
        Optional<RoomType> nextOpt = RoomSignBlockItem.nextHouseTier(currentType);
        if (nextOpt.isEmpty()) {
            return Optional.empty();
        }
        RoomRequirements nextReq = RoomRequirementsManager.get(nextOpt.get());
        BlockPos min = validInstance.minCorner();
        BlockPos max = validInstance.maxCorner();
        List<String> missing = new ArrayList<>();
        int area = (max.getX() - min.getX() + 1) * (max.getZ() - min.getZ() + 1);
        if (area < nextReq.minFloorArea()) {
            missing.add("floor >= " + nextReq.minFloorArea() + " (now " + area + ")");
        }
        missing.addAll(checkRequiredBlocks(level, nextReq,
                min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ()));
        if (missing.isEmpty()) {
            return Optional.of("Ready for Tier " + nextReq.baseTierScore() + " (Shift-click sign to upgrade)");
        }
        return Optional.of("For Tier " + nextReq.baseTierScore() + ": " + String.join(", ", missing));
    }

    public static ScanResult scanRoom(ServerLevel level, UUID villageId, UUID roomId, RoomType type, BlockPos signPos) {
        RoomRequirements reqs = RoomRequirementsManager.get(type);
        if (type.isOutdoor()) {
            return scanOutdoorZone(level, villageId, roomId, type, signPos, reqs);
        }
        return scanEnclosedRoom(level, villageId, roomId, type, signPos, reqs);
    }

    private static ScanResult scanOutdoorZone(ServerLevel level, UUID villageId, UUID roomId, RoomType type,
                                              BlockPos signPos, RoomRequirements reqs) {
        int radius = type == RoomType.GUARD_POST ? 4 : 7;
        int minX = signPos.getX() - radius;
        int maxX = signPos.getX() + radius;
        int minY = signPos.getY() - 1;
        int maxY = signPos.getY() + 3;
        int minZ = signPos.getZ() - radius;
        int maxZ = signPos.getZ() + radius;

        List<String> missing = checkRequiredBlocks(level, reqs, minX, minY, minZ, maxX, maxY, maxZ);
        boolean valid = missing.isEmpty();
        RoomInstance instance = new RoomInstance(
                roomId,
                villageId,
                type,
                signPos.immutable(),
                new BlockPos(minX, signPos.getY(), minZ),
                new BlockPos(maxX, signPos.getY() + 3, maxZ),
                reqs.baseTierScore(),
                reqs.defaultCapacity(),
                valid
        );
        NeoForge.EVENT_BUS.post(new RoomValidatedEvent(villageId, instance, valid));
        return new ScanResult(instance, missing);
    }

    private static ScanResult scanEnclosedRoom(ServerLevel level, UUID villageId, UUID roomId, RoomType type,
                                               BlockPos signPos, RoomRequirements reqs) {
        Set<BlockPos> visitedFloor = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();

        queue.add(signPos);
        visitedFloor.add(signPos);

        int minX = signPos.getX(), minY = signPos.getY(), minZ = signPos.getZ();
        int maxX = signPos.getX(), maxY = signPos.getY(), maxZ = signPos.getZ();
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

        missing.addAll(checkRequiredBlocks(level, reqs, minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + 3, maxZ + 1));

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

    private static List<String> checkRequiredBlocks(ServerLevel level, RoomRequirements reqs,
                                                    int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int[] counts = new int[reqs.requiredBlocks().size()];
        for (BlockPos p : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            BlockState state = level.getBlockState(p);
            for (int i = 0; i < reqs.requiredBlocks().size(); i++) {
                if (reqs.requiredBlocks().get(i).matcher().test(state)) {
                    counts[i]++;
                }
            }
        }
        List<String> missing = new ArrayList<>();
        for (int i = 0; i < reqs.requiredBlocks().size(); i++) {
            RoomRequirements.BlockRequirement req = reqs.requiredBlocks().get(i);
            if (counts[i] < req.count()) {
                missing.add("Needs " + req.count() + "x " + req.label() + " (found " + counts[i] + ")");
            }
        }
        return missing;
    }

    public static final int MAX_OUTLINE_PARTICLES = 32;

    /**
     * Spawns a green (valid) or red (invalid) particle outline around the room's bounding box,
     * capped at {@link #MAX_OUTLINE_PARTICLES} and skipped if no player is within 64 blocks.
     */
    public static void spawnOutlineParticles(ServerLevel level, RoomInstance room, boolean valid) {
        BlockPos min = room.minCorner();
        BlockPos max = room.maxCorner();
        double cx = (min.getX() + max.getX()) * 0.5;
        double cy = (min.getY() + max.getY()) * 0.5;
        double cz = (min.getZ() + max.getZ()) * 0.5;
        if (level.players().stream().noneMatch(p -> p.distanceToSqr(cx, cy, cz) <= 64.0 * 64.0)) {
            return;
        }
        ParticleOptions particle = valid ? ParticleTypes.HAPPY_VILLAGER : INVALID_PARTICLE;
        double y = min.getY() + 0.5;
        int sent = 0;

        for (int x = min.getX(); x <= max.getX() && sent < MAX_OUTLINE_PARTICLES; x += 2) {
            level.sendParticles(particle, x + 0.5, y, min.getZ() + 0.5, 1, 0, 0, 0, 0);
            sent++;
            if (sent < MAX_OUTLINE_PARTICLES) {
                level.sendParticles(particle, x + 0.5, y, max.getZ() + 0.5, 1, 0, 0, 0, 0);
                sent++;
            }
        }
        for (int z = min.getZ(); z <= max.getZ() && sent < MAX_OUTLINE_PARTICLES; z += 2) {
            level.sendParticles(particle, min.getX() + 0.5, y, z + 0.5, 1, 0, 0, 0, 0);
            sent++;
            if (sent < MAX_OUTLINE_PARTICLES) {
                level.sendParticles(particle, max.getX() + 0.5, y, z + 0.5, 1, 0, 0, 0, 0);
                sent++;
            }
        }
    }

    public static int countCappedOutlineParticles(RoomInstance room, int maxParticles) {
        BlockPos min = room.minCorner();
        BlockPos max = room.maxCorner();
        int sent = 0;
        for (int x = min.getX(); x <= max.getX() && sent < maxParticles; x += 2) {
            sent++;
            if (sent < maxParticles) sent++;
        }
        for (int z = min.getZ(); z <= max.getZ() && sent < maxParticles; z += 2) {
            sent++;
            if (sent < maxParticles) sent++;
        }
        return sent;
    }
}
