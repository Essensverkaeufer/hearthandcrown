package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class RoomSignTooltipGameTests {

    @GameTest(template = "test_floor")
    public static void tooltipLinesAndSortedTabCoverAllRoomTypes(GameTestHelper helper) {
        for (RoomType type : RoomType.values()) {
            List<Component> lines = RoomSignBlockItem.buildTooltipLines(type);
            helper.assertTrue(lines.size() >= 3, "Expected >= 3 tooltip lines for " + type);
            for (Component c : lines) {
                helper.assertFalse(c.getString().isBlank(), "Tooltip line must not be blank for " + type);
            }
        }
        List<RoomType> sorted = RoomSignBlockItem.sortedRoomTypes();
        helper.assertTrue(sorted.size() == RoomType.values().length, "Sorted list must contain all room types");
        helper.assertTrue(sorted.getFirst() == RoomType.HOUSE_TIER_1, "Houses must come first in sorted tab");
        helper.assertTrue(sorted.getLast() == RoomType.TOWN_HALL || sorted.getLast() == RoomType.CHAPEL,
                "Civic signs must be grouped at end of sorted tab");
        helper.succeed();
    }
}
