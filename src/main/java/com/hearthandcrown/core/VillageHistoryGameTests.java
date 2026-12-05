package com.hearthandcrown.core;

import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillageHistoryGameTests {

    @GameTest(template = "test_floor")
    public static void historyRollsOverAtThirtyDaysAndSurvivesSaveLoad(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        VillageSavedData data = VillageSavedData.get(helper.getLevel());
        UUID vid = data.createVillage("Chronicleburg", new BlockPos(0, 64, 0), UUID.randomUUID()).villageId();

        for (int day = 0; day < 35; day++) {
            data.recordDailySnapshot(vid, day, 5 + day, 60 + (day % 30), 10 * day);
        }

        List<VillageSavedData.DailyHistoryEntry> hist = data.getHistory(vid);
        helper.assertTrue(hist.size() == 30, "History must cap at 30 days, got " + hist.size());
        helper.assertTrue(hist.getFirst().day() == 5L, "Oldest entry after 35 days must be day 5");
        helper.assertTrue(hist.getLast().day() == 34L, "Newest entry must be day 34");

        CompoundTag saved = data.save(new CompoundTag(), registries);
        VillageSavedData reloaded = VillageSavedData.fromNbt(saved, registries);
        List<VillageSavedData.DailyHistoryEntry> loadedHist = reloaded.getHistory(vid);
        helper.assertTrue(loadedHist.size() == 30, "Reloaded history must have 30 entries");
        helper.assertTrue(loadedHist.getFirst().day() == 5L && loadedHist.getFirst().population() == 10,
                "Reloaded first history entry mismatch");
        helper.assertTrue(loadedHist.getLast().day() == 34L && loadedHist.getLast().treasury() == 340,
                "Reloaded last history entry mismatch");
        helper.succeed();
    }
}
