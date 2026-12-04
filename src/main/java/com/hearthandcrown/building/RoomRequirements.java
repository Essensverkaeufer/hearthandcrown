package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.Predicate;

/**
 * Defines TekTopia-style physical block & size requirements for each RoomType.
 */
public record RoomRequirements(
        int minFloorArea,
        int maxFloorArea,
        int baseTierScore,
        int defaultCapacity,
        List<BlockRequirement> requiredBlocks
) {
    public record BlockRequirement(String label, int count, Predicate<BlockState> matcher) {
        public static BlockRequirement ofBlock(String label, int count, Block block) {
            return new BlockRequirement(label, count, state -> state.is(block));
        }

        public static BlockRequirement ofTag(String label, int count, TagKey<Block> tag) {
            return new BlockRequirement(label, count, state -> state.is(tag));
        }
    }

    public static RoomRequirements forType(RoomType type) {
        return switch (type) {
            case HOUSE_TIER_1 -> new RoomRequirements(9, 64, 1, 2, List.of(
                    BlockRequirement.ofTag("Bed", 1, BlockTags.BEDS)
            ));
            case HOUSE_TIER_2 -> new RoomRequirements(16, 96, 2, 3, List.of(
                    BlockRequirement.ofTag("Bed", 2, BlockTags.BEDS),
                    BlockRequirement.ofBlock("Crafting Table", 1, Blocks.CRAFTING_TABLE)
            ));
            case HOUSE_TIER_3 -> new RoomRequirements(25, 144, 3, 4, List.of(
                    BlockRequirement.ofTag("Bed", 2, BlockTags.BEDS),
                    BlockRequirement.ofBlock("Chest", 1, Blocks.CHEST),
                    BlockRequirement.ofBlock("Bookshelf", 2, Blocks.BOOKSHELF)
            ));
            case MANOR -> new RoomRequirements(48, 256, 4, 6, List.of(
                    BlockRequirement.ofTag("Bed", 3, BlockTags.BEDS),
                    BlockRequirement.ofBlock("Bookshelf", 4, Blocks.BOOKSHELF),
                    BlockRequirement.ofBlock("Lectern", 1, Blocks.LECTERN)
            ));
            case WAREHOUSE -> new RoomRequirements(16, 225, 1, 4, List.of(
                    BlockRequirement.ofBlock("Barrel", 2, Blocks.BARREL),
                    BlockRequirement.ofBlock("Chest", 2, Blocks.CHEST)
            ));
            case MARKET -> new RoomRequirements(12, 144, 1, 2, List.of(
                    BlockRequirement.ofBlock("Barrel", 2, Blocks.BARREL),
                    BlockRequirement.ofTag("Wool Canopy", 4, BlockTags.WOOL)
            ));
            case BAKERY -> new RoomRequirements(12, 96, 2, 2, List.of(
                    BlockRequirement.ofBlock("Furnace", 1, Blocks.FURNACE),
                    BlockRequirement.ofBlock("Crafting Table", 1, Blocks.CRAFTING_TABLE),
                    BlockRequirement.ofBlock("Barrel", 1, Blocks.BARREL)
            ));
            case MILL -> new RoomRequirements(12, 96, 2, 2, List.of(
                    BlockRequirement.ofBlock("Grindstone", 1, Blocks.GRINDSTONE),
                    BlockRequirement.ofBlock("Hay Bale", 2, Blocks.HAY_BLOCK)
            ));
            case SMITHY -> new RoomRequirements(12, 96, 2, 2, List.of(
                    BlockRequirement.ofBlock("Blast Furnace", 1, Blocks.BLAST_FURNACE),
                    BlockRequirement.ofTag("Anvil", 1, BlockTags.ANVIL),
                    BlockRequirement.ofBlock("Grindstone", 1, Blocks.GRINDSTONE)
            ));
            case SAWMILL -> new RoomRequirements(12, 96, 1, 2, List.of(
                    BlockRequirement.ofBlock("Stonecutter", 1, Blocks.STONECUTTER),
                    BlockRequirement.ofBlock("Chest", 1, Blocks.CHEST)
            ));
            case TAVERN -> new RoomRequirements(20, 196, 2, 3, List.of(
                    BlockRequirement.ofBlock("Barrel", 3, Blocks.BARREL),
                    BlockRequirement.ofBlock("Campfire", 1, Blocks.CAMPFIRE)
            ));
            case APOTHECARY -> new RoomRequirements(12, 96, 3, 2, List.of(
                    BlockRequirement.ofBlock("Brewing Stand", 1, Blocks.BREWING_STAND),
                    BlockRequirement.ofBlock("Cauldron", 1, Blocks.CAULDRON)
            ));
            case BARRACKS -> new RoomRequirements(16, 196, 2, 4, List.of(
                    BlockRequirement.ofTag("Bed", 2, BlockTags.BEDS),
                    BlockRequirement.ofBlock("Grindstone", 1, Blocks.GRINDSTONE)
            ));
            case CHAPEL -> new RoomRequirements(20, 225, 3, 2, List.of(
                    BlockRequirement.ofBlock("Lectern", 1, Blocks.LECTERN),
                    BlockRequirement.ofTag("Candles", 2, BlockTags.CANDLES)
            ));
            case TOWN_HALL -> new RoomRequirements(25, 256, 3, 2, List.of(
                    BlockRequirement.ofBlock("Lectern", 1, Blocks.LECTERN),
                    BlockRequirement.ofBlock("Bell", 1, Blocks.BELL)
            ));
            case FARM -> new RoomRequirements(16, 400, 1, 3, List.of(
                    BlockRequirement.ofBlock("Composter", 1, Blocks.COMPOSTER)
            ));
            case LUMBER_CAMP -> new RoomRequirements(16, 400, 1, 2, List.of(
                    BlockRequirement.ofBlock("Chest", 1, Blocks.CHEST)
            ));
            case MINE -> new RoomRequirements(12, 400, 1, 3, List.of(
                    BlockRequirement.ofBlock("Barrel", 1, Blocks.BARREL)
            ));
            case KITCHEN -> new RoomRequirements(12, 96, 2, 2, List.of(
                    BlockRequirement.ofBlock("Smoker", 1, Blocks.SMOKER),
                    BlockRequirement.ofBlock("Barrel", 1, Blocks.BARREL)
            ));
            case BREWERY -> new RoomRequirements(12, 96, 2, 2, List.of(
                    BlockRequirement.ofBlock("Barrel", 2, Blocks.BARREL),
                    BlockRequirement.ofBlock("Cauldron", 1, Blocks.CAULDRON)
            ));
            case BUILDERS_YARD -> new RoomRequirements(16, 225, 1, 3, List.of(
                    BlockRequirement.ofBlock("Crafting Table", 1, Blocks.CRAFTING_TABLE),
                    BlockRequirement.ofBlock("Chest", 1, Blocks.CHEST)
            ));
            case GUARD_POST -> new RoomRequirements(4, 64, 1, 2, List.of(
                    BlockRequirement.ofBlock("Torch / Lantern", 1, Blocks.LANTERN)
            ));
        };
    }
}
