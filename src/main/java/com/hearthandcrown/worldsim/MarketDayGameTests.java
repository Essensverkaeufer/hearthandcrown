package com.hearthandcrown.worldsim;

import com.hearthandcrown.ai.schedule.MarketDayGoal;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Market day (#240). Own batch: the world clock is moved to a market day. */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class MarketDayGameTests {

    private static final long MARKET_NOON = (MarketDay.EVERY_DAYS - 1) * 24_000L + 6_000;

    private MarketDayGameTests() {
    }

    @GameTest(template = "test_field", batch = "marketday", timeoutTicks = 500)
    public static void idleVillagersGatherAndStockDoubles(GameTestHelper helper) {
        var level = helper.getLevel();
        long before = level.getDayTime();
        level.setDayTime(MARKET_NOON);
        helper.assertTrue(MarketDay.isMarketDay(level) && MarketDay.isGatheringTime(level), "noon of day 7 is market time");
        BlockPos market = helper.absolutePos(new BlockPos(8, 2, 3)); // central: the gathering spot is up to 3 blocks around it
        UUID village = VillageSavedData.get(level).createVillage("Fairbrook", market, UUID.randomUUID()).villageId();
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(new RoomInstance(UUID.randomUUID(),
                village, RoomType.MARKET, market, market, market.offset(1, 1, 1), 1, 1, true));
        TownVillager idle = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 3);
        TownVillager merchant = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 5);
        helper.runAfterDelay(2, () -> {
            for (TownVillager v : List.of(idle, merchant)) {
                v.profile().orElseThrow().setTraits(List.of());
                v.profile().orElseThrow().setVillageId(village);
            }
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            var offers = HearthServices.economyOrStub().getMarketOffers(level, village, merchant.getUUID(), player);
            var bread = offers.stream().filter(o -> o.getResult().is(Items.BREAD)).findFirst().orElseThrow();
            helper.assertTrue(bread.getMaxUses() == 16, "market day should double bread stock to 16, got " + bread.getMaxUses());
        });
        helper.succeedWhen(() -> {
            double d = Math.sqrt(idle.distanceToSqr(market.getCenter()));
            helper.assertTrue(d < 5, "idle villager is " + d + " blocks from the market; " + idle.goalSelectorRunning());
            helper.assertTrue(idle.profile().map(p -> p.getMoodModifiers().containsKey(MarketDayGoal.MARKET_DAY)).orElse(false),
                    "no market day mood");
            level.setDayTime(before);
        });
    }
}
