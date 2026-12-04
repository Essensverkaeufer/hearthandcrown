package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class AllRoomTypesValidationGameTests {

    @GameTest(template = "test_field")
    public static void all22RoomTypesValidateAndDetectMissingBlock(GameTestHelper helper) {
        UUID vid = VillageSavedData.get(helper.getLevel())
                .createVillage("RoomTestBurg", helper.absolutePos(new BlockPos(5, 2, 5)), UUID.randomUUID())
                .villageId();

        // Build an 11x11 enclosed room shell (interior 9x9 = 81 blocks, enough for MANOR min 48 even with blocks placed)
        for (int x = 1; x <= 11; x++) {
            for (int z = 1; z <= 11; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE_BRICKS.defaultBlockState());
                helper.setBlock(new BlockPos(x, 5, z), Blocks.OAK_PLANKS.defaultBlockState());
                if (x == 1 || x == 11 || z == 1 || z == 11) {
                    for (int y = 2; y <= 4; y++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
        }

        BlockPos signRel = new BlockPos(5, 2, 5);
        BlockPos signAbs = helper.absolutePos(signRel);

        for (RoomType type : RoomType.values()) {
            clearInterior(helper);
            helper.setBlock(signRel, HearthAndCrownMod.ROOM_SIGNS.get(type).get().defaultBlockState());

            List<Block> reqBlocks = requiredBlocksFor(type);
            for (int i = 0; i < reqBlocks.size(); i++) {
                int rx = 3 + (i % 3);
                int rz = 3 + (i / 3);
                if (rx == 5 && rz == 5) {
                    rx = 7;
                }
                helper.setBlock(new BlockPos(rx, 2, rz), reqBlocks.get(i).defaultBlockState());
            }

            RoomScanner.ScanResult valid = RoomScanner.scanRoom(
                    helper.getLevel(), vid, UUID.randomUUID(), type, signAbs);
            helper.assertTrue(valid.isValid(),
                    "Expected valid " + type + ", missing: " + valid.missingRequirements());

            // Remove the first required block and verify invalidation
            if (!reqBlocks.isEmpty()) {
                helper.setBlock(new BlockPos(3, 2, 3), Blocks.AIR.defaultBlockState());
                RoomScanner.ScanResult invalid = RoomScanner.scanRoom(
                        helper.getLevel(), vid, UUID.randomUUID(), type, signAbs);
                helper.assertTrue(!invalid.isValid() && !invalid.missingRequirements().isEmpty(),
                        "Expected invalid " + type + " after removing key block");
            }
        }
        helper.succeed();
    }

    private static void clearInterior(GameTestHelper helper) {
        for (int x = 2; x <= 10; x++) {
            for (int z = 2; z <= 10; z++) {
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private static List<Block> requiredBlocksFor(RoomType type) {
        return switch (type) {
            case HOUSE_TIER_1 -> List.of(Blocks.RED_BED);
            case HOUSE_TIER_2 -> List.of(Blocks.RED_BED, Blocks.BLUE_BED, Blocks.CRAFTING_TABLE);
            case HOUSE_TIER_3 -> List.of(Blocks.RED_BED, Blocks.BLUE_BED, Blocks.CHEST, Blocks.BOOKSHELF, Blocks.BOOKSHELF);
            case MANOR -> List.of(Blocks.RED_BED, Blocks.BLUE_BED, Blocks.GREEN_BED,
                    Blocks.BOOKSHELF, Blocks.BOOKSHELF, Blocks.BOOKSHELF, Blocks.BOOKSHELF, Blocks.LECTERN);
            case WAREHOUSE -> List.of(Blocks.BARREL, Blocks.BARREL, Blocks.CHEST, Blocks.CHEST);
            case MARKET -> List.of(Blocks.BARREL, Blocks.BARREL,
                    Blocks.WHITE_WOOL, Blocks.WHITE_WOOL, Blocks.RED_WOOL, Blocks.RED_WOOL);
            case BAKERY -> List.of(Blocks.FURNACE, Blocks.CRAFTING_TABLE, Blocks.BARREL);
            case MILL -> List.of(Blocks.GRINDSTONE, Blocks.HAY_BLOCK, Blocks.HAY_BLOCK);
            case SMITHY -> List.of(Blocks.BLAST_FURNACE, Blocks.ANVIL, Blocks.GRINDSTONE);
            case SAWMILL -> List.of(Blocks.STONECUTTER, Blocks.CHEST);
            case TAVERN -> List.of(Blocks.BARREL, Blocks.BARREL, Blocks.BARREL, Blocks.CAMPFIRE);
            case APOTHECARY -> List.of(Blocks.BREWING_STAND, Blocks.CAULDRON);
            case BARRACKS -> List.of(Blocks.RED_BED, Blocks.BLUE_BED, Blocks.GRINDSTONE);
            case CHAPEL -> List.of(Blocks.LECTERN, Blocks.CANDLE, Blocks.CANDLE);
            case TOWN_HALL -> List.of(Blocks.LECTERN, Blocks.BELL);
            case FARM -> List.of(Blocks.COMPOSTER);
            case LUMBER_CAMP -> List.of(Blocks.CHEST);
            case MINE -> List.of(Blocks.BARREL);
            case KITCHEN -> List.of(Blocks.SMOKER, Blocks.BARREL);
            case BREWERY -> List.of(Blocks.BARREL, Blocks.BARREL, Blocks.CAULDRON);
            case BUILDERS_YARD -> List.of(Blocks.CRAFTING_TABLE, Blocks.CHEST);
            case GUARD_POST -> List.of(Blocks.LANTERN);
        };
    }
}
