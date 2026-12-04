package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Trading with merchant villagers through the dialogue's Trade button (#108). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TradeGameTests {

    private TradeGameTests() {
    }

    @GameTest(template = "test_floor", batch = "trade")
    public static void merchantOpensMarketAndPaysTreasury(GameTestHelper helper) {
        TownVillager merchant = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        TownVillager farmer = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 3);
        BlockPos stall = helper.absolutePos(new BlockPos(1, 2, 1));
        var villages = VillageSavedData.get(helper.getLevel());
        UUID village = villages.createVillage("Tradeton", stall, UUID.randomUUID()).villageId();
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(
                new RoomInstance(UUID.randomUUID(), village, RoomType.MARKET, stall, stall, stall, 1, 1, true));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.moveTo(merchant.getX() + 1, merchant.getY(), merchant.getZ());

        helper.runAfterDelay(2, () -> {
            try {
                merchant.profile().orElseThrow().setVillageId(village);
                merchant.profile().orElseThrow().setProfession(ProfessionType.MERCHANT);
                farmer.profile().orElseThrow().setVillageId(village);

                helper.assertTrue(merchant.openMarket(player), "merchant did not open the market");
                helper.assertTrue(merchant.getTradingPlayer() == player, "player is not the trading partner");
                helper.assertTrue(!merchant.getOffers().isEmpty(), "no offers on the merchant");
                helper.assertTrue(merchant.getTalkPartner() == player, "merchant should face the customer while trading");

                MerchantOffer bread = merchant.getOffers().stream().filter(o -> o.getResult().is(Items.BREAD))
                        .findFirst().orElseThrow();
                int before = villages.getVillage(village).orElseThrow().treasuryEmeralds();
                merchant.notifyTrade(bread);
                int after = villages.getVillage(village).orElseThrow().treasuryEmeralds();
                helper.assertTrue(after == before + bread.getCostA().getCount(), "treasury not paid: " + before + " -> " + after);

                player.moveTo(merchant.getX() + 20, merchant.getY(), merchant.getZ());
                merchant.checkTradingPlayer();
                helper.assertTrue(merchant.getTradingPlayer() == null, "walking away should end trading");

                player.moveTo(farmer.getX() + 1, farmer.getY(), farmer.getZ());
                helper.assertTrue(!farmer.openMarket(player), "only merchants run a market stall");
            } finally {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor", batch = "trade")
    public static void noVillageNoMarket(GameTestHelper helper) {
        TownVillager loner = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            try {
                loner.profile().orElseThrow().setProfession(ProfessionType.MERCHANT);
                loner.profile().orElseThrow().setVillageId(null);
                helper.assertTrue(!loner.openMarket(player) && loner.getTradingPlayer() == null,
                        "a merchant without a village must not trade");
            } finally {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
            helper.succeed();
        });
    }
}
