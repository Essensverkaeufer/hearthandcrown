package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 5 villages x 30 villagers with markets and warehouses: economy + AI tick cost (#107). Own batch. */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class EconomyPerformanceGameTests {

    static final double BUDGET_MS = 30.0;

    private EconomyPerformanceGameTests() {
    }

    @GameTest(template = "test_field", batch = "perf_economy", timeoutTicks = 500)
    public static void fiveVillagesOfThirty(GameTestHelper helper) {
        helper.getLevel().setDayTime(2000);
        var level = helper.getLevel();
        var buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        List<TownVillager> everyone = new ArrayList<>();
        List<UUID> villages = new ArrayList<>();
        for (int v = 0; v < 5; v++) {
            BlockPos chest = new BlockPos(1 + v * 3, 2, 6);
            helper.setBlock(chest, Blocks.CHEST);
            ((Container) helper.getBlockEntity(chest)).setItem(0, new ItemStack(Items.BREAD, 64));
            BlockPos at = helper.absolutePos(chest);
            UUID village = VillageSavedData.get(level).createVillage("Perf" + v, at, UUID.randomUUID()).villageId();
            villages.add(village);
            for (RoomType type : List.of(RoomType.MARKET, RoomType.WAREHOUSE)) {
                buildings.registerOrUpdate(new RoomInstance(UUID.randomUUID(), village, type, at, at, at.offset(1, 1, 0), 1, 1, true));
            }
            buildings.registerOrUpdate(new RoomInstance(UUID.randomUUID(), village, RoomType.HOUSE_TIER_1, at, at.offset(0, 0, -5),
                    at.offset(2, 2, -1), 1, 30, true));
            for (int i = 0; i < 30; i++) {
                everyone.add(helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1 + (i % 13), 2, 1 + (v % 5)));
            }
        }
        helper.runAfterDelay(5, () -> {
            for (int i = 0; i < everyone.size(); i++) {
                UUID village = villages.get(i / 30);
                everyone.get(i).profile().ifPresent(p -> p.setVillageId(village));
            }
        });
        helper.runAfterDelay(350, () -> {
            long[] times = level.getServer().getTickTimesNanos();
            double avgMs = java.util.Arrays.stream(times).average().orElse(0) / 1_000_000.0;
            double maxMs = java.util.Arrays.stream(times).max().orElse(0) / 1_000_000.0;
            HearthAndCrownMod.LOGGER.info("[perf] 5 villages x 30 villagers: {} ms/tick average, worst tick {} ms",
                    String.format(java.util.Locale.ROOT, "%.2f", avgMs), String.format(java.util.Locale.ROOT, "%.2f", maxMs));
            helper.assertTrue(avgMs < BUDGET_MS, "150 villagers in 5 villages cost " + avgMs + " ms/tick");
            everyone.forEach(TownVillager::discard);
            helper.succeed();
        });
    }
}
