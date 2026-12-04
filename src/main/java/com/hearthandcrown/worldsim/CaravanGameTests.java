package com.hearthandcrown.worldsim;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Visible trade caravans (#102). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class CaravanGameTests {

    private CaravanGameTests() {
    }

    @GameTest(template = "test_field")
    public static void caravanIsATraderLeadingTwoLlamas(GameTestHelper helper) {
        var spawned = VillageTrade.spawnCaravan(helper.getLevel(), helper.absolutePos(new BlockPos(10, 2, 3)),
                helper.absolutePos(new BlockPos(2, 2, 3)));
        try {
            var trader = spawned.stream().filter(e -> e instanceof WanderingTrader).findFirst().orElse(null);
            helper.assertTrue(trader != null && trader.isInvulnerable() && trader.getTags().contains(VillageTrade.VISUAL),
                    "no visual trader");
            var llamas = spawned.stream().filter(e -> e instanceof TraderLlama).map(e -> (TraderLlama) e).toList();
            helper.assertTrue(llamas.size() == 2, "expected 2 llamas, got " + llamas.size());
            helper.assertTrue(llamas.stream().allMatch(l -> l.getLeashHolder() == trader), "llamas not led by the trader");
            helper.assertTrue(((WanderingTrader) trader).getDespawnDelay() == VillageTrade.CARAVAN_TICKS, "despawn timer");
        } finally {
            spawned.forEach(e -> e.discard());
        }
        helper.succeed();
    }
}
