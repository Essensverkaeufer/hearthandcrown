package com.hearthandcrown.worldsim;

import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.worldsim.InsuranceLedger.Cause;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class InsuranceGameTests {
    private InsuranceGameTests() {}

    @GameTest(template = "test_floor", batch = "disaster_insurance")
    public static void insuredVillagePaysOnceAndReceivesRepairs(GameTestHelper helper) {
        var relative = new BlockPos(2, 3, 2);
        var fire = helper.absolutePos(relative);
        var level = helper.getLevel();
        var towns = VillageSavedData.get(level);
        var village = towns.createVillage("Insurance test", fire, UUID.randomUUID());
        UUID id = village.villageId();
        var insurance = InsuranceLedger.get(level);
        var disasters = new DisasterLedger();
        long now = level.getGameTime();

        try {
            towns.depositEmeralds(id, Cause.FIRE.cost - 1);
            insurance.setEnabled(id, true);
            helper.assertTrue(!DisasterInsurance.fund(level, village, Cause.FIRE, now)
                            && towns.getVillage(id).orElseThrow().treasuryEmeralds() == Cause.FIRE.cost - 1,
                    "An underfunded repair must not debit the treasury");
            towns.depositEmeralds(id, 1 + Cause.FLOOD.cost);

            helper.setBlock(relative.below(), Blocks.NETHERRACK);
            helper.setBlock(relative, Blocks.FIRE);
            disasters.fires.put(id, fire);
            DisasterInsurance.fundFire(level, village);
            helper.assertTrue(towns.getVillage(id).orElseThrow().treasuryEmeralds() == Cause.FLOOD.cost,
                    "Fire response must debit the advertised cost");
            DisasterInsurance.repairFires(level, disasters, now + DisasterInsurance.FIRE_REPAIR_DELAY - 1);
            helper.assertBlockPresent(Blocks.FIRE, relative);
            DisasterInsurance.repairFires(level, disasters, now + DisasterInsurance.FIRE_REPAIR_DELAY);
            helper.assertBlockPresent(Blocks.AIR, relative);

            helper.assertTrue(DisasterInsurance.fund(level, village, Cause.FLOOD, now)
                            && DisasterInsurance.floodCovered(insurance, id, now),
                    "A paid flood claim must protect crops for this storm");
            towns.depositEmeralds(id, 20);
            helper.assertTrue(!DisasterInsurance.fund(level, village, Cause.FLOOD, now)
                            && towns.getVillage(id).orElseThrow().treasuryEmeralds() == 20,
                    "The same flood must never bill the village twice");

            var restored = InsuranceLedger.load(insurance.save(new CompoundTag(), level.registryAccess()),
                    level.registryAccess());
            var history = restored.policies.get(id);
            helper.assertTrue(history.enabled && history.payouts.size() == 2
                            && history.payouts.getFirst().emeralds() == Cause.FIRE.cost
                            && history.payouts.getLast().emeralds() == Cause.FLOOD.cost
                            && DisasterInsurance.floodCovered(restored, id, now),
                    "Insurance settings, payment history and coverage must survive a save");
            helper.succeed();
        } finally {
            insurance.policies.remove(id);
            insurance.setDirty();
        }
    }
}
