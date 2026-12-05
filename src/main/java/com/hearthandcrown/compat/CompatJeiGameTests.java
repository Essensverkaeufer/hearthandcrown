package com.hearthandcrown.compat;

import com.google.gson.JsonParser;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.RoomRequirementsManager;
import com.hearthandcrown.compat.jei.MarketTradeJeiData;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.production.WorkshopRecipes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CompatJeiGameTests {

    @GameTest(template = "test_floor")
    public static void roomRequirementsAndWorkshopRecipesLoaded(GameTestHelper helper) {
        for (RoomType type : RoomType.values()) {
            helper.assertTrue(RoomRequirementsManager.get(type) != null, "Missing requirements for " + type);
        }
        helper.assertTrue(!WorkshopRecipes.atStation(helper.getLevel().getServer(), RoomType.BAKERY).isEmpty(),
                "Expected at least one BAKERY workshop recipe");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void marketTradesLoadWithConditionFiltering(GameTestHelper helper) {
        var level = helper.getLevel();
        var entries = MarketTradeJeiData.loadAll(
                level.getServer().getResourceManager(),
                level.registryAccess(),
                ICondition.IContext.EMPTY);
        helper.assertTrue(entries.stream().anyMatch(e -> e.id().getPath().contains("bread_for_emerald")),
                "Expected bread_for_emerald trade in JEI market catalog, got: " + entries.size());
        helper.assertTrue(entries.stream().anyMatch(e -> e.id().getPath().contains("wheat_buyback")),
                "Expected wheat_buyback trade in JEI market catalog");
        for (var e : entries) {
            helper.assertTrue(!e.payment().isEmpty() && !e.result().isEmpty() && e.dailyStock() > 0,
                    "Invalid market trade entry: " + e.id());
        }

        // Verify unmet neoforge:mod_loaded condition is skipped
        String gatedJson = """
                {
                  "neoforge:conditions": [
                    { "type": "neoforge:mod_loaded", "modid": "nonexistent_mod_xyz" }
                  ],
                  "payment": { "id": "minecraft:emerald", "count": 1 },
                  "result": { "id": "minecraft:bread", "count": 4 },
                  "daily_stock": 8
                }
                """;
        var skipped = MarketTradeJeiData.parse(
                ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "market_trades/gated_test.json"),
                JsonParser.parseString(gatedJson),
                level.registryAccess(),
                ICondition.IContext.EMPTY);
        helper.assertTrue(skipped.isEmpty(), "Trade with unmet mod_loaded condition must be skipped");
        helper.succeed();
    }
}
