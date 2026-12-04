package com.hearthandcrown.compat;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.RoomRequirementsManager;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.production.WorkshopRecipes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CompatJeiGameTests {

    @GameTest(template = "test_floor")
    public static void roomRequirementsAndWorkshopRecipesLoaded(GameTestHelper helper) {
        for (RoomType type : RoomType.values()) {
            helper.assertTrue(RoomRequirementsManager.get(type) != null, "Missing requirements for " + type);
        }
        helper.assertTrue(!WorkshopRecipes.atStation(helper.getLevel().getServer(), RoomType.BAKERY).isEmpty(),
                "Expected at least one BAKERY workshop recipe");
        helper.succeed();
    }
}
