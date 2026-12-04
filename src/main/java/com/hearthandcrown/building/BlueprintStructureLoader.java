package com.hearthandcrown.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Resolves a {@link BlueprintManager.BlueprintDefinition} into concrete block placements,
 * loading {@code data/hearthandcrown/structures/blueprints/*.nbt} when available or falling back
 * to a vanilla-faithful medieval timber-and-stone shell.
 */
public final class BlueprintStructureLoader {

    public record BlockPlacement(BlockPos worldPos, BlockState state) {
    }

    private BlueprintStructureLoader() {
    }

    public static List<BlockPlacement> resolvePlacements(ServerLevel level, BlueprintManager.BlueprintDefinition def, BlockPos origin) {
        return resolvePlacements(level, def, origin, 0);
    }

    /**
     * Counts all non-air blocks in the resolved blueprint grouped by their item form, sorted descending by count.
     */
    public static Map<Item, Integer> countRequiredMaterials(ServerLevel level, BlueprintManager.BlueprintDefinition def) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (BlockPlacement bp : resolveUnrotated(level, def)) {
            Item item = bp.state().getBlock().asItem();
            if (item != Items.AIR) {
                counts.merge(item, 1, Integer::sum);
            }
        }
        List<Map.Entry<Item, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        Map<Item, Integer> result = new LinkedHashMap<>();
        for (var e : sorted) {
            result.put(e.getKey(), e.getValue());
        }
        return result;
    }

    public static List<BlockPlacement> resolvePlacements(ServerLevel level, BlueprintManager.BlueprintDefinition def,
                                                         BlockPos origin, int rotationSteps) {
        int steps = Math.floorMod(rotationSteps, 4);
        List<BlockPlacement> base = resolveUnrotated(level, def);
        if (steps == 0) {
            List<BlockPlacement> shifted = new ArrayList<>(base.size());
            for (BlockPlacement bp : base) {
                shifted.add(new BlockPlacement(origin.offset(bp.worldPos()), bp.state()));
            }
            return shifted;
        }
        int w = def.width();
        int d = def.depth();
        List<BlockPlacement> rotated = new ArrayList<>(base.size());
        for (BlockPlacement bp : base) {
            BlockPos local = bp.worldPos();
            BlockPos rot = switch (steps) {
                case 1 -> new BlockPos(d - 1 - local.getZ(), local.getY(), local.getX());
                case 2 -> new BlockPos(w - 1 - local.getX(), local.getY(), d - 1 - local.getZ());
                case 3 -> new BlockPos(local.getZ(), local.getY(), w - 1 - local.getX());
                default -> local;
            };
            rotated.add(new BlockPlacement(origin.offset(rot), bp.state()));
        }
        return rotated;
    }

    private static List<BlockPlacement> resolveUnrotated(ServerLevel level, BlueprintManager.BlueprintDefinition def) {
        ResourceLocation templateId = ResourceLocation.fromNamespaceAndPath(
                def.id().getNamespace(),
                "blueprints/" + def.id().getPath().replace("blueprints/", "")
        );
        Optional<StructureTemplate> template = level.getStructureManager().get(templateId);
        if (template.isPresent()) {
            CompoundTag tag = template.get().save(new CompoundTag());
            ListTag paletteTag = tag.getList("palette", Tag.TAG_COMPOUND);
            ListTag blocksTag = tag.getList("blocks", Tag.TAG_COMPOUND);
            if (!paletteTag.isEmpty() && !blocksTag.isEmpty()) {
                var blockLookup = level.holderLookup(Registries.BLOCK);
                List<BlockState> palette = new ArrayList<>(paletteTag.size());
                for (int i = 0; i < paletteTag.size(); i++) {
                    palette.add(NbtUtils.readBlockState(blockLookup, paletteTag.getCompound(i)));
                }
                List<BlockPlacement> result = new ArrayList<>();
                for (int i = 0; i < blocksTag.size(); i++) {
                    CompoundTag bt = blocksTag.getCompound(i);
                    ListTag posTag = bt.getList("pos", Tag.TAG_INT);
                    int stateIdx = bt.getInt("state");
                    if (posTag.size() == 3 && stateIdx >= 0 && stateIdx < palette.size()) {
                        BlockState state = palette.get(stateIdx);
                        if (!state.isAir()) {
                            BlockPos p = new BlockPos(posTag.getInt(0), posTag.getInt(1), posTag.getInt(2));
                            result.add(new BlockPlacement(p, state));
                        }
                    }
                }
                return result;
            }
        }
        return generateMedievalShell(def, BlockPos.ZERO);
    }

    private static List<BlockPlacement> generateMedievalShell(BlueprintManager.BlueprintDefinition def, BlockPos origin) {
        List<BlockPlacement> list = new ArrayList<>();
        int w = def.width();
        int h = Math.min(5, def.height());
        int d = def.depth();

        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                list.add(new BlockPlacement(origin.offset(x, 0, z), Blocks.COBBLESTONE.defaultBlockState()));
                boolean edge = x == 0 || z == 0 || x == w - 1 || z == d - 1;
                boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
                if (edge) {
                    for (int y = 1; y < h; y++) {
                        if (x == w / 2 && z == 0 && (y == 1 || y == 2)) {
                            continue;
                        }
                        BlockState state = corner
                                ? Blocks.OAK_LOG.defaultBlockState()
                                : (y == 1 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
                        list.add(new BlockPlacement(origin.offset(x, y, z), state));
                    }
                }
                list.add(new BlockPlacement(origin.offset(x, h, z), Blocks.SPRUCE_PLANKS.defaultBlockState()));
            }
        }
        return list;
    }
}
