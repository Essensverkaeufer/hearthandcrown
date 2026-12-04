package com.hearthandcrown.core;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageEconomy;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import com.hearthandcrown.core.village.VillageSavedData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class LedgerEconomyGameTests {

    @GameTest(template = "test_floor")
    public static void villageEconomySyncsThroughSnapshotPayload(GameTestHelper helper) {
        UUID vid = VillageSavedData.get(helper.getLevel())
                .createVillage("Econburg", new BlockPos(0, 64, 0), UUID.randomUUID())
                .villageId();
        VillageEconomy live = HearthServices.economyOrStub().getVillageEconomy(helper.getLevel(), vid);
        helper.assertTrue(live != null, "IEconomyService.getVillageEconomy must not return null");

        VillageEconomy sample = new VillageEconomy(
                18,
                14,
                3L,
                List.of(new ItemStack(Items.BREAD, 12), new ItemStack(Items.OAK_PLANKS, 32)),
                Map.of(CitizenTier.PEASANT, 2),
                Map.of(RoomType.BAKERY, 1, RoomType.FARM, 2)
        );
        var econSummary = VillageSnapshotPayload.EconomySummary.from(sample);
        VillageSnapshotPayload payload = new VillageSnapshotPayload(
                true, vid, "Econburg", new BlockPos(0, 64, 0), 128, 3, 85, 50, "",
                List.of(), List.of(), econSummary, List.of("Oakford Caravan (Active)"));

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            VillageSnapshotPayload.CODEC.encode(buf, payload);
            VillageSnapshotPayload decoded = VillageSnapshotPayload.CODEC.decode(buf);

            var out = decoded.economy();
            helper.assertTrue(out.expectedDailyTax() == 18, "expectedDailyTax mismatch");
            helper.assertTrue(out.lastTaxIncome() == 14, "lastTaxIncome mismatch");
            helper.assertTrue(out.lastTaxDay() == 3L, "lastTaxDay mismatch");
            helper.assertTrue(out.topStock().size() == 2 && out.topStock().getFirst().is(Items.BREAD),
                    "topStock round-trip mismatch");
            helper.assertTrue(Integer.valueOf(2).equals(out.unmetNeedsByTier().get("PEASANT")),
                    "unmetNeedsByTier round-trip mismatch");
            helper.assertTrue(Integer.valueOf(1).equals(out.workersByWorkshop().get("BAKERY")),
                    "workersByWorkshop round-trip mismatch");
            helper.assertTrue(decoded.tradeSummaries().size() == 1, "tradeSummaries round-trip mismatch");
        } finally {
            buf.release();
        }
        helper.succeed();
    }
}
