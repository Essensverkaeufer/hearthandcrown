package com.hearthandcrown.production;

import com.hearthandcrown.worldsim.VillageSeasons.Season;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class SeasonalCropGameTests {
    private SeasonalCropGameTests() {}

    @GameTest(template = "test_floor")
    public static void autumnIncreasesGrowthAndWinterSlowsIt(GameTestHelper helper) {
        helper.assertTrue(SeasonalCrops.grantsBonus(Season.AUTUMN, 0.24), "autumn bonus not applied");
        helper.assertTrue(!SeasonalCrops.grantsBonus(Season.AUTUMN, 0.25), "autumn bonus exceeds 25%");
        helper.assertTrue(!SeasonalCrops.grantsBonus(Season.SPRING, 0), "spring growth changed");
        helper.assertTrue(!SeasonalCrops.suppresses(Season.WINTER, 0.49), "winter should allow half of growth");
        helper.assertTrue(SeasonalCrops.suppresses(Season.WINTER, 0.5), "winter should stop half of growth");
        helper.assertTrue(!SeasonalCrops.suppresses(Season.SUMMER, 0.99), "summer growth changed");
        helper.succeed();
    }
}
