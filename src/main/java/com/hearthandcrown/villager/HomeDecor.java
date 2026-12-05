package com.hearthandcrown.villager;

import com.hearthandcrown.api.model.RoomInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Happy villagers slowly decorate their home (#249): a lantern if the room has none, potted flowers
 * on tables and shelves, carpets on open floor. Only air blocks inside the room's bounds are ever
 * filled, never next to a door, and never on top of beds, chests or workstations. Each room holds at
 * most {@link #CAP_PER_ROOM} decorations (counting decorations the player placed).
 */
public final class HomeDecor {

    public static final int CAP_PER_ROOM = 4;
    public static final float MIN_MOOD = 70f;

    private static final List<Block> POTTED = List.of(Blocks.POTTED_POPPY, Blocks.POTTED_DANDELION,
            Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_ALLIUM, Blocks.POTTED_OXEYE_DAISY, Blocks.POTTED_CORNFLOWER,
            Blocks.POTTED_FERN, Blocks.POTTED_AZURE_BLUET);
    private static final List<Block> CARPETS = List.of(Blocks.RED_CARPET, Blocks.GREEN_CARPET, Blocks.BROWN_CARPET,
            Blocks.BLUE_CARPET, Blocks.YELLOW_CARPET, Blocks.WHITE_CARPET);

    /** A block {@link #tryDecorate} would place, and where. */
    public record Decoration(BlockPos pos, BlockState state) {
    }

    private HomeDecor() {
    }

    public static boolean isDecoration(BlockState state) {
        Block b = state.getBlock();
        return b instanceof FlowerPotBlock || b instanceof CarpetBlock || b instanceof LanternBlock;
    }

    public static int countDecorations(ServerLevel level, RoomInstance room) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(room.minCorner(), room.maxCorner())) {
            if (isDecoration(level.getBlockState(p))) n++;
        }
        return n;
    }

    /** Picks the next decoration for the room, or null if it is full or has no free spot. */
    @Nullable
    public static Decoration plan(ServerLevel level, RoomInstance room, RandomSource random) {
        if (!room.valid() || countDecorations(level, room) >= CAP_PER_ROOM) return null;
        boolean hasLight = false;
        List<BlockPos> floor = new ArrayList<>();
        List<BlockPos> surfaces = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(room.minCorner(), room.maxCorner())) {
            BlockState here = level.getBlockState(p);
            if (here.getBlock() instanceof LanternBlock || here.is(Blocks.TORCH) || here.is(Blocks.WALL_TORCH)) {
                hasLight = true;
            }
            if (!here.isAir() || nextToDoor(level, p)) continue;
            BlockPos belowPos = p.below();
            BlockState below = level.getBlockState(belowPos);
            if (!below.isFaceSturdy(level, belowPos, Direction.UP) || isProtected(below)) continue;
            // Headroom: keep walkways passable (a decoration never sits right under a low ceiling).
            if (!level.getBlockState(p.above()).isAir() && p.getY() < room.maxCorner().getY()) continue;
            if (p.getY() == room.minCorner().getY()) {
                floor.add(p.immutable());
            } else if (!level.getBlockState(p.below(2)).isAir()) {
                surfaces.add(p.immutable()); // a table or shelf top standing on something
            }
        }
        if (!hasLight && !floor.isEmpty()) {
            return new Decoration(pick(floor, random), Blocks.LANTERN.defaultBlockState());
        }
        if (!surfaces.isEmpty() && (floor.isEmpty() || random.nextBoolean())) {
            return new Decoration(pick(surfaces, random), POTTED.get(random.nextInt(POTTED.size())).defaultBlockState());
        }
        if (!floor.isEmpty()) {
            // Flower pots also go into corners and along walls when there is no table.
            if (random.nextInt(3) == 0) {
                List<BlockPos> walls = floor.stream().filter(p -> solidNeighbours(level, p) >= 1).toList();
                if (!walls.isEmpty()) {
                    return new Decoration(pick(walls, random), POTTED.get(random.nextInt(POTTED.size())).defaultBlockState());
                }
            }
            return new Decoration(pick(floor, random), CARPETS.get(random.nextInt(CARPETS.size())).defaultBlockState());
        }
        return null;
    }

    /** Places the next decoration. Returns it, or null if nothing was placed. */
    @Nullable
    public static Decoration tryDecorate(ServerLevel level, RoomInstance room, RandomSource random) {
        Decoration d = plan(level, room, random);
        if (d == null || !level.getBlockState(d.pos()).isAir()) return null;
        level.setBlock(d.pos(), d.state(), Block.UPDATE_ALL);
        return d;
    }

    private static BlockPos pick(List<BlockPos> list, RandomSource random) {
        return list.get(random.nextInt(list.size()));
    }

    /** Beds, chests, workstations and other block entities are never built on top of. */
    private static boolean isProtected(BlockState state) {
        return state.is(BlockTags.BEDS) || state.getBlock() instanceof BaseEntityBlock || state.hasBlockEntity()
                || isWorkstation(state) || isDecoration(state);
    }

    private static boolean isWorkstation(BlockState state) {
        Block b = state.getBlock();
        return b == Blocks.CRAFTING_TABLE || b == Blocks.FURNACE || b == Blocks.SMOKER || b == Blocks.BLAST_FURNACE
                || b == Blocks.ANVIL || b == Blocks.CARTOGRAPHY_TABLE || b == Blocks.FLETCHING_TABLE
                || b == Blocks.SMITHING_TABLE || b == Blocks.LOOM || b == Blocks.STONECUTTER
                || b == Blocks.GRINDSTONE || b == Blocks.COMPOSTER || b == Blocks.CAULDRON;
    }

    private static boolean nextToDoor(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(p.relative(d)).getBlock() instanceof DoorBlock) return true;
        }
        return level.getBlockState(p).getBlock() instanceof DoorBlock;
    }

    private static int solidNeighbours(ServerLevel level, BlockPos p) {
        int n = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos q = p.relative(d);
            if (level.getBlockState(q).isFaceSturdy(level, q, d.getOpposite())) n++;
        }
        return n;
    }
}
