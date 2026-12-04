package com.hearthandcrown.core;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IHearthConfig;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class HearthConfigGameTests {

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void configValuesWithinValidBounds(GameTestHelper helper) {
        IHearthConfig cfg = HearthServices.config();
        helper.assertTrue(cfg.defaultVillageRadius() >= 32, "radius too small");
        helper.assertTrue(cfg.maxVillagesPerPlayer() >= 1, "maxVillagesPerPlayer < 1");
        helper.assertTrue(cfg.starterVillagerCount() >= 0, "starterVillagerCount < 0");
        helper.succeed();
    }
}
