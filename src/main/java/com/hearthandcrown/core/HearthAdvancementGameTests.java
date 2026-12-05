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

    @GameTest(template = "test_floor", batch = "advancements")
    public static void tutorialAdvancementChainAwardsInOrder(GameTestHelper helper) {
        String[] chain = {
                "found_village",
                "build_first_house",
                "first_villager_home",
                "build_first_workshop",
                "open_ledger",
                "collect_first_taxes"
        };
        var advancements = helper.getLevel().getServer().getAdvancements();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            for (int i = 0; i < chain.length; i++) {
                String id = chain[i];
                AdvancementHolder holder = advancements.get(
                        ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, id));
                helper.assertTrue(holder != null, "Missing tutorial advancement: " + id);
                if (i > 0) {
                    ResourceLocation expectedParent = ResourceLocation.fromNamespaceAndPath(
                            HearthAndCrownMod.MOD_ID, chain[i - 1]);
                    helper.assertTrue(holder.value().parent().isPresent()
                                    && holder.value().parent().get().equals(expectedParent),
                            id + " should have parent " + expectedParent);
                }
                HearthMilestones.award(player, id);
                helper.assertTrue(player.getAdvancements().getOrStartProgress(holder).isDone(),
                        id + " should complete after HearthMilestones.award");
            }
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
