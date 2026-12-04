package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Physical work for lumberjacks and miners (#59). Lumberjacks fell whole natural trees near their
 * camp and replant; miners dig exposed natural stone and ore near their mine, never inside rooms.
 */
public final class Gathering {

    public static final int LUMBER_RADIUS = 16;
    public static final int MINE_RADIUS = 10;
    static final int MAX_TREE_LOGS = 64;

    private Gathering() {
    }

    // --- lumber ------------------------------------------------------------------------------

    /** Base log of the nearest natural tree around the camp, or null. */
    @Nullable
    public static BlockPos findTree(ServerLevel level, RoomInstance camp, BlockPos from) {
        BlockPos center = camp.signPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-LUMBER_RADIUS, -4, -LUMBER_RADIUS),
                center.offset(LUMBER_RADIUS, 6, LUMBER_RADIUS))) {
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (!s.is(BlockTags.LOGS) || level.getBlockState(p.below()).is(BlockTags.LOGS)) continue;
            if (!isNaturalTree(level, p)) continue;
            double d = p.distSqr(from);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }

    /** A trunk counts as a tree only if natural (non-persistent) leaves touch its logs: log houses are safe. */
    static boolean isNaturalTree(ServerLevel level, BlockPos base) {
        for (BlockPos log : treeLogs(level, base)) {
            for (BlockPos n : BlockPos.betweenClosed(log.offset(-2, -1, -2), log.offset(2, 2, 2))) {
                BlockState s = level.getBlockState(n);
                if (s.is(BlockTags.LEAVES) && s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Connected logs from {@code base} upwards (including diagonals), capped. */
    static List<BlockPos> treeLogs(ServerLevel level, BlockPos base) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(base.immutable());
        while (!queue.isEmpty() && out.size() < MAX_TREE_LOGS) {
            BlockPos p = queue.poll();
            if (!seen.add(p) || !level.getBlockState(p).is(BlockTags.LOGS)) continue;
            out.add(p);
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) {
                if (n.getY() >= base.getY()) queue.add(n.immutable());
            }
        }
        return out;
    }

    /** Fells the tree at {@code base}: all logs drop, a matching sapling is planted. Returns the drops. */
    public static List<ItemStack> fell(ServerLevel level, BlockPos base, @Nullable Entity by) {
        List<ItemStack> drops = new ArrayList<>();
        BlockState baseState = level.getBlockState(base);
        for (BlockPos log : treeLogs(level, base)) {
            BlockState s = level.getBlockState(log);
            drops.addAll(Block.getDrops(s, level, log, null, by, ItemStack.EMPTY));
            level.destroyBlock(log, false, by);
        }
        Block sapling = saplingFor(baseState);
        if (sapling != null && level.getBlockState(base).isAir() && level.getBlockState(base.below()).is(BlockTags.DIRT)) {
            level.setBlock(base, sapling.defaultBlockState(), 3);
        }
        return drops;
    }

    @Nullable
    static Block saplingFor(BlockState log) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
        String path = id.getPath().replace("stripped_", "").replace("_log", "_sapling").replace("_wood", "_sapling");
        ResourceLocation sap = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), path);
        return BuiltInRegistries.BLOCK.containsKey(sap) ? BuiltInRegistries.BLOCK.get(sap) : Blocks.OAK_SAPLING;
    }

    // --- mining ------------------------------------------------------------------------------

    /** Nearest exposed natural stone/ore around the mine, at or below its sign, outside every room. */
    @Nullable
    public static BlockPos findRock(ServerLevel level, RoomInstance mine, BlockPos from) {
        List<RoomInstance> rooms = roomsOf(mine.villageId());
        BlockPos center = mine.signPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-MINE_RADIUS, -MINE_RADIUS, -MINE_RADIUS),
                center.offset(MINE_RADIUS, 0, MINE_RADIUS))) {
            if (!level.isLoaded(p) || !isMineable(level.getBlockState(p)) || !exposed(level, p)) continue;
            if (rooms.stream().anyMatch(r -> inside(r, p))) continue;
            double d = p.distSqr(from);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }

    public static boolean isMineable(BlockState s) {
        return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Tags.Blocks.ORES);
    }

    private static boolean exposed(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.values()) {
            if (level.getBlockState(p.relative(d)).isAir()) return true;
        }
        return false;
    }

    public static List<ItemStack> mine(ServerLevel level, BlockPos rock, @Nullable Entity by) {
        BlockState s = level.getBlockState(rock);
        // Mined as with a stone pickaxe: stone gives cobblestone, ores give their drops.
        List<ItemStack> drops = Block.getDrops(s, level, rock, null, by, new ItemStack(net.minecraft.world.item.Items.STONE_PICKAXE));
        level.destroyBlock(rock, false, by);
        return drops;
    }

    private static List<RoomInstance> roomsOf(UUID village) {
        List<RoomInstance> out = new ArrayList<>();
        for (RoomType t : RoomType.values()) out.addAll(HearthServices.buildingsOrStub().getRooms(village, t));
        return out;
    }

    private static boolean inside(RoomInstance r, BlockPos p) {
        return p.getX() >= r.minCorner().getX() && p.getX() <= r.maxCorner().getX()
                && p.getY() >= r.minCorner().getY() && p.getY() <= r.maxCorner().getY()
                && p.getZ() >= r.minCorner().getZ() && p.getZ() <= r.maxCorner().getZ();
    }
}
