package com.hearthandcrown.economy;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class MarketPriceGameTests {
    private MarketPriceGameTests() {}

    @GameTest(template = "test_floor")
    public static void completedTradesRepriceGoodsAndDecayAfterReload(GameTestHelper helper) {
        var sale = MarketStalls.trades(helper.getLevel())
                .get(ResourceLocation.fromNamespaceAndPath("hearthandcrown", "bread_for_emerald"));
        var buyback = MarketStalls.trades(helper.getLevel())
                .get(ResourceLocation.fromNamespaceAndPath("hearthandcrown", "wheat_buyback"));
        helper.assertTrue(sale != null && buyback != null, "Expected bread and wheat offers in market");
        long day = 15;
        UUID village = UUID.randomUUID();
        UUID neighbor = UUID.randomUUID();
        var prices = new MarketPriceMemory();
        var bread = prices.quote(village, day, sale, 0, 8, 0);
        var wheat = prices.quote(village, day, buyback, 0, 4, 0);
        for (int i = 0; i < 24; i++) {
            prices.record(village, day, bread);
        }
        for (int i = 0; i < 3; i++) {
            prices.record(village, day, wheat);
        }
        var registry = helper.getLevel().registryAccess();
        var reloaded = MarketPriceMemory.load(prices.save(new CompoundTag(), registry), registry);
        helper.assertValueEqual(reloaded.quote(village, day, sale, 0, 8, 0).getCostA().getCount(),
                2, "scarce bread price");
        helper.assertValueEqual(reloaded.quote(village, day, buyback, 0, 4, 0).getResult().getCount(),
                1, "surplus wheat buyback");
        helper.assertValueEqual(reloaded.quote(neighbor, day, sale, 0, 8, 0).getCostA().getCount(),
                1, "nearby village's unrelated price");
        helper.assertValueEqual(reloaded.quote(village, day + 1, sale, 0, 8, 0).getCostA().getCount(),
                1, "bread price after decay");
        helper.assertValueEqual(reloaded.quote(village, day + 2, buyback, 0, 4, 0).getResult().getCount(),
                2, "wheat payout after decay");
        helper.succeed();
    }
}
