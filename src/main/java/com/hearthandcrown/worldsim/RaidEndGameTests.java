package com.hearthandcrown.worldsim;

import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Raid end detection (#207). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class RaidEndGameTests {

    private RaidEndGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void raidEndsWhenAllRaidersAreDead(GameTestHelper helper) {
        var level = helper.getLevel();
        UUID village = VillageSavedData.get(level).createVillage("Holdfast", helper.absolutePos(new BlockPos(2, 1, 2)),
                UUID.randomUUID()).villageId();
        var a = helper.spawn(EntityType.ZOMBIE, 1, 2, 1);
        var b = helper.spawn(EntityType.ZOMBIE, 3, 2, 3);
        VillageDefense.trackRaid(level, village, List.of(a.getUUID(), b.getUUID()));
        VillageDefense.raiseAlarm(level, village, helper.absolutePos(new BlockPos(2, 2, 2)));
        var data = DefenseLedger.get(level);
        try {
            helper.assertTrue(VillageDefense.checkRaids(level, false) == 0, "raid ended while raiders live");
            a.kill();
            helper.assertTrue(VillageDefense.checkRaids(level, false) == 0, "raid ended with one raider left");
            b.kill();
            helper.assertTrue(VillageDefense.checkRaids(level, false) == 1, "raid did not end");
            helper.assertTrue(!data.activeRaids.containsKey(village) && !data.alarms.containsKey(village),
                    "raid or alarm still recorded");
        } finally {
            data.activeRaids.remove(village);
            data.alarms.remove(village);
        }
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void activeRaidSurvivesSaveLoad(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        var before = new DefenseLedger();
        UUID village = UUID.randomUUID();
        before.activeRaids.put(village, new DefenseLedger.ActiveRaid(List.of(UUID.randomUUID(), UUID.randomUUID()), 1234));
        var after = DefenseLedger.load(before.save(new CompoundTag(), registry), registry);
        helper.assertTrue(before.activeRaids.equals(after.activeRaids), "active raid lost: " + after.activeRaids);
        helper.succeed();
    }
}
