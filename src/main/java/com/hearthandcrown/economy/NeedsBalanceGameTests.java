package com.hearthandcrown.economy;

import com.hearthandcrown.api.model.CitizenTier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Needs penalty grace period and tier caps (#224). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class NeedsBalanceGameTests {

    private NeedsBalanceGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void penaltyIsCappedAndBonusKept(GameTestHelper helper) {
        helper.assertTrue(NeedsGrace.mood(25, CitizenTier.PEASANT, false) == -20f, "peasant cap");
        helper.assertTrue(NeedsGrace.mood(25, CitizenTier.NOBLE, false) == -50f, "noble feels the full lack");
        helper.assertTrue(NeedsGrace.mood(65, CitizenTier.PEASANT, false) == -10f, "small shortfall uncapped");
        helper.assertTrue(NeedsGrace.mood(25, CitizenTier.BURGHER, true) == 0f, "no penalty during grace");
        helper.assertTrue(NeedsGrace.mood(90, CitizenTier.PEASANT, true) == 15f, "bonus still applies");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void newVillageGetsThreeDaysGrace(GameTestHelper helper) {
        var grace = NeedsGrace.get(helper.getLevel());
        UUID village = UUID.randomUUID();
        long t = 1_000_000L;
        helper.assertTrue(grace.inGrace(village, t), "first sight starts the grace period");
        helper.assertTrue(grace.inGrace(village, t + NeedsGrace.GRACE_TICKS - 1), "still in grace before 3 days");
        helper.assertTrue(!grace.inGrace(village, t + NeedsGrace.GRACE_TICKS), "grace over after 3 days");
        helper.succeed();
    }
}
