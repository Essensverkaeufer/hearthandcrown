package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.bond.PlayerBond;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Merchant offers API (#105) and bond discounts (#83). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class MerchantTradingGameTests {

    private MerchantTradingGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void bondChangesPrices(GameTestHelper helper) {
        helper.assertTrue(MerchantTrading.priceDiff(4, 0) == 0, "stranger pays full price");
        helper.assertTrue(MerchantTrading.priceDiff(4, 30) == 0, "friend: 5% of 4 rounds to 0");
        helper.assertTrue(MerchantTrading.priceDiff(10, 30) == -1, "friend: 5% of 10 is 1 off");
        helper.assertTrue(MerchantTrading.priceDiff(4, 60) == -1, "close friend always saves 1 on 2+");
        helper.assertTrue(MerchantTrading.priceDiff(10, 85) == -2, "devoted: 15% of 10 rounds to 2 off");
        helper.assertTrue(MerchantTrading.priceDiff(1, 85) == 0, "a price of 1 never drops to 0");
        helper.assertTrue(MerchantTrading.priceDiff(4, -5) == 1, "wary players pay 1 more");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void noMarketNoOffers(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MerchantOffers offers = HearthServices.economyOrStub().getMarketOffers(helper.getLevel(), UUID.randomUUID(),
                UUID.randomUUID(), player);
        helper.assertTrue(offers.isEmpty(), "a village without a market should offer nothing");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void merchantSellsWithDiscountStockAndTreasury(GameTestHelper helper) {
        TownVillager merchant = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        BlockPos stall = helper.absolutePos(new BlockPos(2, 2, 3));
        var villages = VillageSavedData.get(helper.getLevel());
        UUID village = villages.createVillage("Tradeton", stall, UUID.randomUUID()).villageId();
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(
                new RoomInstance(UUID.randomUUID(), village, RoomType.MARKET, stall, stall, stall, 1, 1, true));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var economy = HearthServices.economyOrStub();

        helper.runAfterDelay(2, () -> {
            var profile = merchant.profile().orElseThrow();
            MerchantOffers full = economy.getMarketOffers(helper.getLevel(), village, merchant.getUUID(), player);
            MerchantOffer logs = find(helper, full, Items.WHEAT);
            helper.assertTrue(logs.getCostA().getCount() == 4, "stranger price should be 4 logs, got " + logs.getCostA());

            PlayerBond.addBond(profile, player.getUUID(), 85);
            MerchantOffers cheap = economy.getMarketOffers(helper.getLevel(), village, merchant.getUUID(), player);
            helper.assertTrue(find(helper, cheap, Items.WHEAT).getCostA().getCount() == 3, "devoted price should be 3 logs");

            int before = villages.getVillage(village).orElseThrow().treasuryEmeralds();
            MerchantOffer bread = find(helper, cheap, Items.BREAD);
            int stock = bread.getMaxUses();
            for (int i = 0; i < stock; i++) {
                economy.onMarketTrade(helper.getLevel(), village, merchant.getUUID(), player, bread);
            }
            int after = villages.getVillage(village).orElseThrow().treasuryEmeralds();
            helper.assertTrue(after - before == stock * bread.getCostA().getCount(),
                    "treasury should get the emeralds: " + before + " -> " + after);
            MerchantOffer soldOut = find(helper, economy.getMarketOffers(helper.getLevel(), village, merchant.getUUID(), player), Items.BREAD);
            helper.assertTrue(soldOut.isOutOfStock(), "bread should be sold out for today");
            helper.succeed();
        });
    }

    private static MerchantOffer find(GameTestHelper helper, MerchantOffers offers, net.minecraft.world.item.Item result) {
        for (MerchantOffer o : offers) {
            if (o.getResult().is(result)) return o;
        }
        helper.fail("no offer selling " + result + " in " + offers.size() + " offers");
        return null;
    }
}
