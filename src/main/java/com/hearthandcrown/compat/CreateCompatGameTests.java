package com.hearthandcrown.compat;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.HearthConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CreateCompatGameTests {

    @GameTest(template = "test_floor")
    public static void createCompatSafeWithoutCreateAndReadsConfig(GameTestHelper helper) {
        helper.assertFalse(CreateCompat.isCreateLoaded(),
                "Create should not be loaded in base GameTest environment");
        helper.assertTrue(HearthConfig.createScanRadius() >= 1, "createScanRadius must be >= 1");
        helper.assertTrue(HearthConfig.createMaxSpeedBonus() >= 0.0f, "createMaxSpeedBonus must be >= 0");

        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        float mult = CreateCompat.getProductionSpeedMultiplier(helper.getLevel(), pos, RoomType.MILL);
        int bonusPct = CreateCompat.getBonusPercent(helper.getLevel(), pos, RoomType.SMITHY);
        helper.assertTrue(mult == 1.0f, "Multiplier must be 1.0f when Create is absent");
        helper.assertTrue(bonusPct == 0, "Bonus percent must be 0 when Create is absent");
        helper.succeed();
    }
}
