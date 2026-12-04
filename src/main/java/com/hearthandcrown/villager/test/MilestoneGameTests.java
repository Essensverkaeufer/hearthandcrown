package com.hearthandcrown.villager.test;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.bond.PlayerBond;
import com.hearthandcrown.villager.social.SocialGraph;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Advancements awarded from villager events (#117). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MilestoneGameTests {

    private MilestoneGameTests() {
    }

    private static boolean done(GameTestHelper helper, ServerPlayer player, String id) {
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, id));
        helper.assertTrue(holder != null, "advancement " + id + " not loaded");
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    @GameTest(template = "test_floor", batch = "advancements")
    public static void devotedBondAndWeddingAwardAdvancements(GameTestHelper helper) {
        TownVillager a = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 1);
        TownVillager b = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 1);
        helper.runAfterDelay(2, () -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            try {
                var village = VillageSavedData.get(helper.getLevel())
                        .createVillage("Wedton", helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2)), player.getUUID());
                var pa = a.profile().orElseThrow();
                var pb = b.profile().orElseThrow();
                for (var p : List.of(pa, pb)) p.setVillageId(village.villageId());

                PlayerBond.addBond(pa, player.getUUID(), PlayerBond.DEVOTED);
                helper.assertTrue(done(helper, player, "devoted_bond"), "devoted_bond not awarded");
                SocialGraph.marry(helper.getLevel(), pa, pb);
                helper.assertTrue(done(helper, player, "first_marriage"), "first_marriage not awarded");
            } finally {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
            helper.succeed();
        });
    }
}
