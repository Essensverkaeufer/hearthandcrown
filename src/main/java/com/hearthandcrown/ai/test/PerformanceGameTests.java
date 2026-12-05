package com.hearthandcrown.ai.test;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 100 villagers must stay well inside the 50 ms tick budget (#116). Own batch: nothing else runs. */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PerformanceGameTests {

    /** Generous so CI runners don't flake; the measured number is logged for comparisons. */
    static final double BUDGET_MS = 25.0;

    private PerformanceGameTests() {
    }

    @GameTest(template = "test_field", batch = "perf", timeoutTicks = 400)
    public static void hundredVillagersTick(GameTestHelper helper) {
        helper.getLevel().setDayTime(2000);
        UUID village = UUID.randomUUID();
        List<TownVillager> crowd = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            crowd.add(helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1 + (i % 13), 2, 1 + (i / 13) % 5));
        }
        helper.runAfterDelay(5, () -> crowd.forEach(v -> v.profile().ifPresent(p -> p.setVillageId(village))));
        // Warm up 150 ticks, then average the server's own tick timings over the last 100 ticks.
        helper.runAfterDelay(250, () -> {
            long[] times = helper.getLevel().getServer().getTickTimesNanos();
            double avgMs = java.util.Arrays.stream(times).average().orElse(0) / 1_000_000.0;
            double maxMs = java.util.Arrays.stream(times).max().orElse(0) / 1_000_000.0;
            HearthAndCrownMod.LOGGER.info("[perf] 100 TownVillagers: {} ms/tick average, worst tick {} ms (last {} ticks)",
                    String.format(java.util.Locale.ROOT, "%.2f", avgMs), String.format(java.util.Locale.ROOT, "%.2f", maxMs),
                    times.length);
            helper.assertTrue(avgMs < BUDGET_MS, "100 villagers cost " + avgMs + " ms/tick");
            crowd.forEach(TownVillager::discard);
            helper.succeed();
        });
    }
}
