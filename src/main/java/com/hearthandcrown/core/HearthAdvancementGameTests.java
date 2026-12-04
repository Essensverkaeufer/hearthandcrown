package com.hearthandcrown.core;

import com.hearthandcrown.api.HearthMilestones;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class HearthAdvancementGameTests {

    @GameTest(template = "test_floor", batch = "advancements")
    public static void milestoneTriggerAwardsAdvancement(GameTestHelper helper) {
        ResourceLocation advId = ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "found_village");
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(advId);
        helper.assertTrue(holder != null, "Advancement hearthandcrown:found_village not loaded");

        // A FakePlayer never joins, so its advancement listeners are not registered; use a joined mock player.
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            HearthMilestones.award(player, "found_village");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(holder).isDone(),
                    "found_village advancement should be completed after HearthMilestones.award");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
