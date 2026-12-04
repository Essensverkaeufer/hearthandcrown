package com.hearthandcrown.core;

import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CharterUpgradeGameTests {

    @GameTest(template = "test_floor")
    public static void charterUpgradeExpandsRadiusAndCapsAtMax(GameTestHelper helper) {
        VillageSavedData data = VillageSavedData.get(helper.getLevel());
        UUID owner = UUID.randomUUID();
        UUID villageId = data.createVillage("Expandville", new BlockPos(0, 64, 0), owner).villageId();

        data.setRadius(villageId, 64);
        data.depositEmeralds(villageId, 100);

        // Insufficient emeralds rejected
        helper.assertFalse(data.tryExpandRadius(villageId, 32, 160, 200),
                "Upgrade must fail when treasury is below cost");
        helper.assertTrue(data.getRadius(villageId) == 64, "Radius must stay 64 on failed upgrade");

        // Valid upgrades: 64 -> 96 -> 128 -> 160
        helper.assertTrue(data.tryExpandRadius(villageId, 32, 160, 32), "First upgrade should succeed");
        helper.assertTrue(data.getRadius(villageId) == 96, "Radius should be 96");
        helper.assertTrue(data.getVillage(villageId).orElseThrow().treasuryEmeralds() == 68,
                "Treasury should be 68 after spending 32");

        helper.assertTrue(data.tryExpandRadius(villageId, 32, 160, 32), "Second upgrade should succeed");
        helper.assertTrue(data.tryExpandRadius(villageId, 32, 160, 32), "Third upgrade should succeed");
        helper.assertTrue(data.getRadius(villageId) == 160, "Radius should reach max 160");

        // Cannot exceed max
        data.depositEmeralds(villageId, 100);
        helper.assertFalse(data.tryExpandRadius(villageId, 32, 160, 32),
                "Upgrade must fail when already at max radius");
        helper.assertTrue(data.getRadius(villageId) == 160, "Radius must remain capped at 160");

        helper.succeed();
    }
}
