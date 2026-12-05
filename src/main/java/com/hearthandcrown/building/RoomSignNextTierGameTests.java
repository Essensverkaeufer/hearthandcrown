package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class RoomSignNextTierGameTests {

    @GameTest(template = "test_field")
    public static void houseSignShowsNextTierRequirements(GameTestHelper helper) {
        // 1. Item tooltip checks
        List<String> t1Lines = RoomSignBlockItem.buildTooltipLines(RoomType.HOUSE_TIER_1).stream()
                .map(Component::getString).toList();
        helper.assertTrue(t1Lines.stream().anyMatch(s -> s.startsWith("For Tier 2:") && s.contains("Crafting Table")),
                "HOUSE_TIER_1 tooltip should list Tier 2 delta, got: " + t1Lines);

        List<String> t2Lines = RoomSignBlockItem.buildTooltipLines(RoomType.HOUSE_TIER_2).stream()
                .map(Component::getString).toList();
        helper.assertTrue(t2Lines.stream().anyMatch(s -> s.startsWith("For Tier 3:") && s.contains("Bookshelf")),
                "HOUSE_TIER_2 tooltip should list Tier 3 delta, got: " + t2Lines);

        helper.assertTrue(RoomSignBlockItem.nextTierDeltaTooltip(RoomType.MANOR).isEmpty(),
                "MANOR should have no next house tier");

        // 2. Live room scan check for a 3x3 Tier 1 house (missing floor area, 2nd bed, crafting table)
        BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 1));
        for (int dx = 0; dx < 3; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                helper.getLevel().setBlock(origin.offset(dx, 0, dz), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        helper.getLevel().setBlock(origin, Blocks.RED_BED.defaultBlockState(), 3);

        RoomInstance t1Instance = new RoomInstance(
                UUID.randomUUID(), UUID.randomUUID(), RoomType.HOUSE_TIER_1,
                origin.offset(1, 0, 1), origin, origin.offset(2, 2, 2), 1, 2, true);

        Optional<String> missingOpt = RoomScanner.missingForNextTier(
                helper.getLevel(), RoomType.HOUSE_TIER_1, t1Instance);
        helper.assertTrue(missingOpt.isPresent(), "Expected next-tier hint for HOUSE_TIER_1");
        String hint = missingOpt.get();
        helper.assertTrue(hint.startsWith("For Tier 2:") && hint.contains("Crafting Table"),
                "Expected missing Tier 2 items in hint, got: " + hint);

        // 3. Large room with 2 beds + crafting table reports ready for Tier 2
        BlockPos bigMin = helper.absolutePos(new BlockPos(6, 2, 1));
        BlockPos bigMax = bigMin.offset(3, 2, 3); // 4x4 = 16 floor area
        helper.getLevel().setBlock(bigMin, Blocks.RED_BED.defaultBlockState(), 3);
        helper.getLevel().setBlock(bigMin.offset(1, 0, 0), Blocks.BLUE_BED.defaultBlockState(), 3);
        helper.getLevel().setBlock(bigMin.offset(2, 0, 0), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);

        RoomInstance readyInstance = new RoomInstance(
                UUID.randomUUID(), UUID.randomUUID(), RoomType.HOUSE_TIER_1,
                bigMin.offset(1, 0, 1), bigMin, bigMax, 1, 2, true);
        Optional<String> readyOpt = RoomScanner.missingForNextTier(
                helper.getLevel(), RoomType.HOUSE_TIER_1, readyInstance);
        helper.assertTrue(readyOpt.isPresent() && readyOpt.get().startsWith("Ready for Tier 2"),
                "Expected Ready for Tier 2 message, got: " + readyOpt);

        helper.succeed();
    }
}
