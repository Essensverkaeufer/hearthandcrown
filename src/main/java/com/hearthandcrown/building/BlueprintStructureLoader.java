package com.hearthandcrown.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.List;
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
                            BlockPos p = origin.offset(posTag.getInt(0), posTag.getInt(1), posTag.getInt(2));
                            result.add(new BlockPlacement(p, state));
                        }
                    }
                }
                return result;
            }
        }
        return generateMedievalShell(def, origin);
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
