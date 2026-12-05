package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.worldsim.VillageSeasons.Season;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class SeasonalMarketGameTests {
    private SeasonalMarketGameTests() {}

    @GameTest(template = "test_floor")
    public static void merchantsAndStallsFilterSeasonalTrades(GameTestHelper helper) {
        UUID village = UUID.randomUUID();
        UUID merchant = UUID.randomUUID();
        UUID room = UUID.randomUUID();
        var position = helper.absolutePos(new BlockPos(2, 2, 2));
        var buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        buildings.registerOrUpdate(new RoomInstance(room, village, RoomType.MARKET, position,
                position, position, 1, 1, true));
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var level = helper.getLevel();
        var saplings = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "spring_oak_saplings");
        var stew = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "winter_rabbit_stew");
        var bread = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "bread_for_emerald");

        try {
            for (var season : Season.values()) {
                var trades = MarketStalls.trades(level, season);
                helper.assertTrue(trades.containsKey(saplings) == (season == Season.SPRING)
                                && trades.containsKey(stew) == (season == Season.WINTER) && trades.containsKey(bread),
                        "Stall season filter did not match " + season);
                var offers = MerchantTrading.offers(level, village, merchant, player, season);
                helper.assertTrue(offers.stream().anyMatch(offer -> offer.getResult().is(Items.OAK_SAPLING))
                                == (season == Season.SPRING),
                        "Merchant sapling trade was wrong in " + season);
                helper.assertTrue(offers.stream().anyMatch(offer -> offer.getResult().is(Items.RABBIT_STEW))
                                == (season == Season.WINTER),
                        "Merchant stew trade was wrong in " + season);
                helper.assertTrue(offers.stream().anyMatch(offer -> offer.getResult().is(Items.BREAD)),
                        "Existing year-round trades must remain available");
            }
            helper.succeed();
        } finally {
            buildings.remove(village, room);
        }
    }
}
