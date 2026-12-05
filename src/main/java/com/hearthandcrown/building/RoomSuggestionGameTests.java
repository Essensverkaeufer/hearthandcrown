package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class RoomSuggestionGameTests {

    @GameTest(template = "test_field")
    public static void roomWithBedAndDoorSuggestsHouseTier1(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE_BRICKS);
                helper.setBlock(new BlockPos(x, 5, z), Blocks.OAK_PLANKS);
                boolean wall = x == 1 || x == 5 || z == 1 || z == 5;
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE_BRICKS : Blocks.AIR);
                }
            }
        }
        helper.setBlock(new BlockPos(3, 2, 1), Blocks.OAK_DOOR);
        helper.setBlock(new BlockPos(3, 3, 1), Blocks.AIR);
        helper.setBlock(new BlockPos(2, 2, 4), Blocks.RED_BED);
        BlockPos signRel = new BlockPos(4, 2, 4);
        helper.setBlock(signRel, HearthAndCrownMod.ROOM_SIGNS.get(RoomType.BAKERY).get().defaultBlockState());

        Optional<RoomScanner.RoomSuggestion> suggestion =
                RoomScanner.suggestRoomType(helper.getLevel(), helper.absolutePos(signRel));
        helper.assertTrue(suggestion.isPresent(), "Expected a room type suggestion");
        helper.assertTrue(suggestion.get().suggestedType() == RoomType.HOUSE_TIER_1,
                "Expected HOUSE_TIER_1 suggestion, got " + suggestion.get().suggestedType());
        helper.succeed();
    }
}
