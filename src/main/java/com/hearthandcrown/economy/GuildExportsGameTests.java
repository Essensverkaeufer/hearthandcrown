package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.economy.GuildContractLedger.Offer;
import com.hearthandcrown.economy.GuildContractLedger.Status;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class GuildExportsGameTests {
    private GuildExportsGameTests() {}

    @GameTest(template = "test_floor")
    public static void guildPaysForCompleteOrdersAndExpiresMissedDeadlines(GameTestHelper helper) {
        var relative = new BlockPos(2, 2, 2);
        helper.setBlock(relative, Blocks.BARREL);
        var position = helper.absolutePos(relative);
        var stock = (Container) helper.getBlockEntity(relative);
        var level = helper.getLevel();
        var towns = VillageSavedData.get(level);
        var village = towns.createVillage("Guild test", position, UUID.randomUUID());
        UUID id = village.villageId();
        UUID roomId = UUID.randomUUID();
        var buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        buildings.registerOrUpdate(new RoomInstance(roomId, id, RoomType.WAREHOUSE, position,
                position, position, 1, 1, true));

        try {
            long start = 10_000;
            var ledger = new GuildContractLedger();
            GuildExports.check(level, ledger, village, start);
            var order = ledger.contract(id);
            helper.assertTrue(order != null && order.offer() == Offer.BREAD && order.status() == Status.ACTIVE
                    && order.deadline() == start + GuildExports.TERM, "The guild must issue a three-day bread order");
            var summary = GuildExports.activeSummary(ledger, id, start).orElseThrow();
            helper.assertTrue(summary.item().equals(ResourceLocation.withDefaultNamespace("bread"))
                            && summary.amount() == 32 && summary.emeralds() == 12
                            && summary.remainingTicks() == GuildExports.TERM,
                    "The ledger view must expose the current terms");
            helper.assertTrue(GuildExports.activeSummary(ledger, id, order.deadline()).isEmpty(),
                    "The ledger view must hide expired orders before the next server sample");
            var reloaded = GuildContractLedger.load(ledger.save(new CompoundTag(), level.registryAccess()),
                    level.registryAccess());
            helper.assertTrue(order.equals(reloaded.contract(id)), "The active order must survive serialization");

            stock.setItem(0, new ItemStack(Items.BREAD, 20));
            stock.setItem(1, new ItemStack(Items.BREAD, 11));
            GuildExports.check(level, reloaded, village, start + 1);
            helper.assertTrue(stock.countItem(Items.BREAD) == 31 && reloaded.contract(id).status() == Status.ACTIVE,
                    "An incomplete shipment must leave all stock in place");

            stock.setItem(1, new ItemStack(Items.BREAD, 14));
            GuildExports.check(level, reloaded, village, start + 2);
            var paid = towns.getVillage(id).orElseThrow();
            helper.assertTrue(stock.countItem(Items.BREAD) == 2 && reloaded.contract(id).status() == Status.FULFILLED,
                    "A complete shipment must remove exactly 32 bread across stacks");
            helper.assertTrue(GuildExports.activeSummary(reloaded, id, start + 2).isEmpty(),
                    "The ledger view must hide fulfilled orders");
            helper.assertTrue(paid.treasuryEmeralds() == 12 && paid.prestige() == 1,
                    "A complete shipment must credit the treasury and prestige together");

            GuildExports.check(level, reloaded, paid, start + GuildExports.INTERVAL - 1);
            helper.assertTrue(reloaded.contract(id).status() == Status.FULFILLED,
                    "A completed order must remain settled until the next term");
            GuildExports.check(level, reloaded, paid, start + GuildExports.INTERVAL);
            var next = reloaded.contract(id);
            helper.assertTrue(next.offer() == Offer.TOOLS && next.status() == Status.ACTIVE,
                    "The next term must issue a new order");
            for (int slot = 2; slot < 18; slot++) {
                stock.setItem(slot, new ItemStack(Items.IRON_PICKAXE));
            }
            GuildExports.check(level, reloaded, paid, next.deadline());
            helper.assertTrue(reloaded.contract(id).status() == Status.EXPIRED
                    && stock.countItem(Items.IRON_PICKAXE) == 16 && towns.getVillage(id).orElseThrow().equals(paid),
                    "A late shipment must expire without removing tools or paying a reward");
            helper.succeed();
        } finally {
            buildings.remove(id, roomId);
        }
    }
}
