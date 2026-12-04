package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.NeedStatus;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageEconomy;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Economy overview API for the Town Ledger (#104). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class VillageEconomyGameTests {

    private VillageEconomyGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void unknownVillageIsEmpty(GameTestHelper helper) {
        VillageEconomy e = HearthServices.economyOrStub().getVillageEconomy(helper.getLevel(), UUID.randomUUID());
        helper.assertTrue(e.topStock().isEmpty() && e.expectedDailyTax() == 0 && e.lastTaxDay() == -1,
                "an unknown village should report nothing: " + e);
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void reportsStockNeedsAndWorkers(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 2, 1);
        BlockPos b = new BlockPos(3, 2, 1);
        helper.setBlock(a, Blocks.CHEST);
        helper.setBlock(b, Blocks.BARREL);
        ((Container) helper.getBlockEntity(a)).setItem(0, new ItemStack(Items.WHEAT, 30));
        ((Container) helper.getBlockEntity(a)).setItem(1, new ItemStack(Items.BREAD, 10));
        ((Container) helper.getBlockEntity(b)).setItem(0, new ItemStack(Items.WHEAT, 5));
        UUID village = VillageSavedData.get(helper.getLevel())
                .createVillage("Ledgerton", helper.absolutePos(a), UUID.randomUUID()).villageId();
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(new RoomInstance(UUID.randomUUID(),
                village, RoomType.WAREHOUSE, helper.absolutePos(a), helper.absolutePos(new BlockPos(0, 2, 0)),
                helper.absolutePos(new BlockPos(4, 3, 2)), 1, 4, true));
        TownVillager hungry = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 3);

        helper.runAfterDelay(2, () -> {
            var p = hungry.profile().orElseThrow();
            p.setVillageId(village);
            p.setUnmetNeeds(List.of(new NeedStatus("food", 0.2f, true)));
            VillageEconomy e = HearthServices.economyOrStub().getVillageEconomy(helper.getLevel(), village);
            helper.assertTrue(!e.topStock().isEmpty() && e.topStock().getFirst().is(Items.WHEAT)
                    && e.topStock().getFirst().getCount() == 35, "wheat should top the stock with 35: " + e.topStock());
            helper.assertTrue(e.topStock().size() == 2 && e.topStock().get(1).is(Items.BREAD), "bread second: " + e.topStock());
            helper.assertTrue(e.unmetNeedsByTier().getOrDefault(CitizenTier.PEASANT, 0) == 1,
                    "one peasant with unmet needs: " + e.unmetNeedsByTier());
            helper.assertTrue(e.lastTaxDay() == -1, "no taxes collected yet");
            helper.succeed();
        });
    }
}
