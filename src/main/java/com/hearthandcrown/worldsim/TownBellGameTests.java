package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Town alarm via the vanilla bell (#100). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class TownBellGameTests {

    private TownBellGameTests() {
    }

    @GameTest(template = "test_floor", timeoutTicks = 700)
    public static void bellTogglesAlarmWithCooldown(GameTestHelper helper) {
        var level = helper.getLevel();
        UUID village = UUID.randomUUID();
        BlockPos bell = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.assertTrue(VillageDefense.ring(level, village, bell) == VillageDefense.Ring.ALARM, "first ring should alarm");
        helper.assertTrue(VillageDefense.ring(level, village, bell) == VillageDefense.Ring.COOLDOWN, "spam ring ignored");
        helper.assertTrue(DefenseLedger.get(level).alarms.containsKey(village), "alarm should still run");
        helper.runAfterDelay(VillageDefense.RING_COOLDOWN + 5, () -> {
            helper.assertTrue(VillageDefense.ring(level, village, bell) == VillageDefense.Ring.ALL_CLEAR,
                    "ringing again after the cooldown ends the alarm");
            helper.assertTrue(!DefenseLedger.get(level).alarms.containsKey(village), "alarm not cleared");
            helper.succeed();
        });
    }

    @GameTest(template = "test_field", timeoutTicks = 400)
    public static void guardRalliesToTheBell(GameTestHelper helper) {
        helper.getLevel().setDayTime(2000);
        TownVillager guard = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 3);
        UUID village = UUID.randomUUID();
        BlockPos rally = helper.absolutePos(new BlockPos(12, 2, 3));
        helper.runAfterDelay(2, () -> {
            var p = guard.profile().orElseThrow();
            p.setTraits(List.of());
            p.setVillageId(village);
            p.setProfession(ProfessionType.GUARD);
        });
        helper.runAfterDelay(25, () -> VillageDefense.raiseAlarm(helper.getLevel(), village, rally));
        helper.succeedWhen(() -> {
            double d = Math.sqrt(guard.distanceToSqr(rally.getCenter()));
            helper.assertTrue(d < 3, "guard is " + d + " blocks from the bell");
            DefenseLedger.get(helper.getLevel()).alarms.remove(village);
        });
    }
}
