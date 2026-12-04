package com.hearthandcrown.core;

import com.hearthandcrown.api.model.ExpeditionSummary;
import com.hearthandcrown.api.model.TradeRouteSummary;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class LedgerTradeTabGameTests {

    @GameTest(template = "test_floor")
    public static void tradeRoutesAndExpeditionsRoundTripInSnapshot(GameTestHelper helper) {
        UUID vid = UUID.randomUUID();
        UUID routeId = UUID.randomUUID();
        UUID partyId = UUID.randomUUID();

        var route = new TradeRouteSummary(
                routeId, "Oakford", ResourceLocation.withDefaultNamespace("bread"),
                16, true, 8, 48_000L);
        var exp = new ExpeditionSummary(
                partyId, "Ruined Watchtower", 3, 72_000L, true, false);

        VillageSnapshotPayload in = new VillageSnapshotPayload(
                true, vid, "Tradeville", new BlockPos(0, 64, 0), 128,
                5, 80, 50, "", List.of(), List.of(),
                VillageSnapshotPayload.EconomySummary.EMPTY, List.of(), ItemStack.EMPTY,
                List.of(), List.of(), List.of(route), List.of(exp));

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            VillageSnapshotPayload.CODEC.encode(buf, in);
            VillageSnapshotPayload out = VillageSnapshotPayload.CODEC.decode(buf);

            helper.assertTrue(out.tradeRoutes().size() == 1, "Expected 1 trade route");
            TradeRouteSummary rOut = out.tradeRoutes().get(0);
            helper.assertTrue(rOut.routeId().equals(routeId), "routeId mismatch");
            helper.assertTrue("Oakford".equals(rOut.partnerName()), "partnerName mismatch");
            helper.assertTrue(rOut.amount() == 16 && rOut.importing() && rOut.price() == 8, "route fields mismatch");
            helper.assertTrue(rOut.nextCaravan() == 48_000L, "nextCaravan mismatch");

            helper.assertTrue(out.expeditions().size() == 1, "Expected 1 expedition");
            ExpeditionSummary eOut = out.expeditions().get(0);
            helper.assertTrue(eOut.partyId().equals(partyId), "partyId mismatch");
            helper.assertTrue("Ruined Watchtower".equals(eOut.destination()), "destination mismatch");
            helper.assertTrue(eOut.partySize() == 3 && eOut.arrival() == 72_000L && !eOut.returned(),
                    "expedition fields mismatch");
        } finally {
            buf.release();
        }
        helper.succeed();
    }
}
