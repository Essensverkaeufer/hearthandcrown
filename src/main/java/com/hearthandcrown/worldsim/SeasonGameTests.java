package com.hearthandcrown.worldsim;

import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class SeasonGameTests {
    private SeasonGameTests() {}

    @GameTest(template = "test_floor")
    public static void calendarAdvancesAndKeepsItsStartOnReload(GameTestHelper helper) {
        long start = 100;
        long duration = SeasonCalendar.SEASON_TICKS;
        var calendar = new SeasonCalendar(start);
        var registries = helper.getLevel().registryAccess();
        var saved = calendar.save(new CompoundTag(), registries);
        helper.assertValueEqual(saved.getInt("DataVersion"), 1, "calendar data version");
        var reloaded = SeasonCalendar.load(saved, registries);
        helper.assertValueEqual(reloaded.at(start + duration - 1), VillageSeasons.Season.SPRING, "before summer");
        helper.assertValueEqual(reloaded.at(start + duration), VillageSeasons.Season.SUMMER, "summer");
        helper.assertValueEqual(reloaded.at(start + duration * 2), VillageSeasons.Season.AUTUMN, "autumn");
        helper.assertValueEqual(reloaded.at(start + duration * 3), VillageSeasons.Season.WINTER, "winter");
        helper.assertValueEqual(reloaded.at(start + duration * 4), VillageSeasons.Season.SPRING, "next year");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void springCheersAndWarmShelterCancelsWinterPenalty(GameTestHelper helper) {
        var villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        var key = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "season");
        helper.runAfterDelay(3, () -> {
            var profile = villager.profile().orElseThrow();
            try {
                VillageSeasons.applyMood(villager.getUUID(), VillageSeasons.Season.SPRING, false);
                helper.assertValueEqual(profile.getMoodModifiers().get(key).delta(), 4f, "spring mood");
                VillageSeasons.applyMood(villager.getUUID(), VillageSeasons.Season.WINTER, false);
                helper.assertValueEqual(profile.getMoodModifiers().get(key).delta(), -5f, "exposed winter mood");
                VillageSeasons.applyMood(villager.getUUID(), VillageSeasons.Season.WINTER, true);
                helper.assertTrue(!profile.getMoodModifiers().containsKey(key), "warm villager kept winter penalty");
                helper.succeed();
            } finally {
                villager.discard();
            }
        });
    }
}
