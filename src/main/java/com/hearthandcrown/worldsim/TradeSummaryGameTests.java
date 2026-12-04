package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Trade route and expedition summaries for the ledger (#189). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class TradeSummaryGameTests {

    private TradeSummaryGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void summariesListOnlyThisVillage(GameTestHelper helper) {
        var level = helper.getLevel();
        UUID village = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        var trade = TradeLedger.get(level);
        var route = new TradeLedger.Route(UUID.randomUUID(), village, 2, helper.absolutePos(BlockPos.ZERO),
                ResourceLocation.withDefaultNamespace("wheat"), 16, true, level.getGameTime() + 2400, 3);
        trade.routes.put(route.id, route);
        var foreign = new TradeLedger.Route(UUID.randomUUID(), other, 1, helper.absolutePos(BlockPos.ZERO),
                ResourceLocation.withDefaultNamespace("bread"), 4, false, level.getGameTime() + 100, 1);
        trade.routes.put(foreign.id, foreign);
        var expeditions = ExpeditionLedger.get(level);
        var party = new ExpeditionLedger.Party(UUID.randomUUID(), village, "ruins", level.getGameTime() + 12000,
                List.of(new CompoundTag(), new CompoundTag()), List.of(), true, false);
        expeditions.parties.put(party.id, party);
        try {
            var worldSim = HearthServices.worldSimOrStub();
            var routes = worldSim.getTradeRoutes(level, village);
            helper.assertTrue(routes.size() == 1, "expected 1 route, got " + routes);
            var r = routes.getFirst();
            helper.assertTrue(r.importing() && r.amount() == 16 && r.item().getPath().equals("wheat")
                    && !r.partnerName().isEmpty(), "route summary wrong: " + r);
            var trips = worldSim.getExpeditions(level, village);
            helper.assertTrue(trips.size() == 1 && trips.getFirst().partySize() == 2
                    && trips.getFirst().destination().equals("ruins") && !trips.getFirst().returned(),
                    "expedition summary wrong: " + trips);
        } finally {
            trade.routes.remove(route.id);
            trade.routes.remove(foreign.id);
            expeditions.parties.remove(party.id);
        }
        helper.succeed();
    }
}
