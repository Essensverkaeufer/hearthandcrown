package com.hearthandcrown.ai.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Villagers go home when it rains (#238). Own batch: rain is world-wide. */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShelterGameTests {

    private ShelterGameTests() {
    }

    @GameTest(template = "test_field", batch = "weather", timeoutTicks = 500)
    public static void idleVillagerWalksHomeInTheRain(GameTestHelper helper) {
        var level = helper.getLevel();
        level.setDayTime(6000);
        UUID village = UUID.randomUUID();
        RoomInstance house = new RoomInstance(UUID.randomUUID(), village, RoomType.HOUSE_TIER_1,
                helper.absolutePos(new BlockPos(12, 2, 3)), helper.absolutePos(new BlockPos(11, 2, 2)),
                helper.absolutePos(new BlockPos(13, 3, 4)), 1, 2, true);
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(house);
        // Two villagers: consecutive entity ids, so both odd and even ids are covered (goal throttles once
        // only worked for even ids because goals are evaluated on even ticks).
        List<TownVillager> both = List.of(helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 3),
                helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 4));
        helper.runAfterDelay(2, () -> {
            for (TownVillager v : both) {
                var p = v.profile().orElseThrow();
                p.setTraits(List.of());
                p.setVillageId(village);
                HearthServices.buildingsOrStub().claimBedInRoom(village, v.getUUID(), house.roomId());
            }
            level.setWeatherParameters(0, 6000, true, false);
        });
        helper.succeedWhen(() -> {
            for (TownVillager v : both) {
                double d = Math.sqrt(v.distanceToSqr(helper.absolutePos(new BlockPos(12, 2, 3)).getCenter()));
                helper.assertTrue(d < 3.0, "villager " + v.getId() + " is " + d + " blocks from home; raining="
                        + level.isRaining() + " sky=" + level.canSeeSky(v.blockPosition().above()) + " biome=" + level.getBiome(v.blockPosition()).getRegisteredName() + " " + v.getActivity() + " " + v.goalSelectorRunning());
            }
            level.setWeatherParameters(6000, 0, false, false);
        });
    }
}
