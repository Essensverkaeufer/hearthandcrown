package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.Immigration;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Newcomers move into happy villages with free beds (#110). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ImmigrationGameTests {

    private ImmigrationGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void arrivalRule(GameTestHelper helper) {
        helper.assertTrue(!Immigration.shouldArrive(0, 90, 10), "no free bed, no newcomer");
        helper.assertTrue(!Immigration.shouldArrive(2, 59, 10), "unhappy villages attract nobody");
        helper.assertTrue(!Immigration.shouldArrive(2, 70, 1), "content villages wait 2 days");
        helper.assertTrue(Immigration.shouldArrive(2, 70, 2), "content village after 2 days");
        helper.assertTrue(Immigration.shouldArrive(2, 85, 1), "very happy villages get one a day");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void happyVillageWithBedsGetsANewcomer(GameTestHelper helper) {
        TownVillager founder = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);

        helper.runAfterDelay(2, () -> {
            // Created in the same tick as the check, so the live daily immigration can't touch it first.
            BlockPos center = helper.absolutePos(new BlockPos(2, 1, 2));
            var data = VillageSavedData.get(helper.getLevel()).createVillage("Welcomeford", center, UUID.randomUUID());
            UUID village = data.villageId();
            ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(new RoomInstance(UUID.randomUUID(),
                    village, RoomType.HOUSE_TIER_1, center, center, center.offset(3, 2, 3), 1, 3, true));
            VillagerProfile p = founder.profile().orElseThrow();
            p.setTraits(List.of());
            p.setVillageId(village);
            // Other systems (economy needs: -50 when nothing is supplied) may already have touched the mood.
            List.copyOf(p.getMoodModifiers().keySet()).forEach(p::removeMoodModifier);
            p.putMoodModifier(ResourceLocation.fromNamespaceAndPath("hearthandcrown", "test_joy"),
                    new VillagerProfile.MoodModifier(25f, 0));
            long day = 1_000_000; // far ahead of the real clock, so the live daily check can't interfere
            UUID newcomer = Immigration.tryArrive(helper.getLevel(), data, day);
            try {
                helper.assertTrue(newcomer != null, "a happy village with free beds should get a newcomer; mood="
                        + p.getHappiness() + " mods=" + p.getMoodModifiers() + " people="
                        + HearthServices.villagerRegistryOrStub().getVillagers(village).size());
                UUID arrived = newcomer;
                helper.assertTrue(HearthServices.villagerRegistryOrStub().getVillagers(village).stream()
                        .anyMatch(x -> x.getVillagerId().equals(arrived)), "newcomer not part of the village");
                helper.assertTrue(Immigration.tryArrive(helper.getLevel(), data, day) == null,
                        "only one newcomer per day");
            } finally {
                if (newcomer != null && helper.getLevel().getEntity(newcomer) != null) {
                    helper.getLevel().getEntity(newcomer).discard();
                }
            }
            helper.succeed();
        });
    }
}
