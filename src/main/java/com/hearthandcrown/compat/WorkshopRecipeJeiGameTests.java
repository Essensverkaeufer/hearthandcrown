package com.hearthandcrown.compat;

import com.google.gson.JsonParser;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.compat.jei.MarketTradeJeiData;
import com.hearthandcrown.compat.jei.WorkshopRecipeJeiData;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Verifies JEI workshop recipe loading with NeoForge ConditionalOps filtering
 * and seasonal badge extraction on market trades (#304).
 */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorkshopRecipeJeiGameTests {

    private WorkshopRecipeJeiGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void workshopRecipesLoadAndFilterConditions(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var entries = WorkshopRecipeJeiData.loadAll(
                server.getResourceManager(),
                level.registryAccess(),
                ICondition.IContext.EMPTY);

        helper.assertTrue(!entries.isEmpty(), "Expected vanilla workshop recipes to load for JEI");
        boolean hasBakery = entries.stream().anyMatch(e -> e.station() == RoomType.BAKERY);
        boolean hasKitchen = entries.stream().anyMatch(e -> e.station() == RoomType.KITCHEN);
        helper.assertTrue(hasBakery && hasKitchen,
                "Expected Bakery and Kitchen workshop recipes in JEI catalog, got " + entries.size() + " entries");

        String header = WorkshopRecipeJeiData.formatStationHeader(RoomType.BAKERY, 140);
        helper.assertTrue("Bakery (7s)".equals(header), "Unexpected station header: " + header);

        // Unmet neoforge:item_exists condition must be filtered out
        String conditionalJson = """
                {
                  "neoforge:conditions": [
                    { "type": "neoforge:item_exists", "item": "nonexistent_mod:phantom_loaf" }
                  ],
                  "station": "bakery",
                  "ingredients": [{ "item": "minecraft:wheat", "count": 2 }],
                  "result": { "id": "minecraft:bread", "count": 1 },
                  "work_ticks": 100
                }
                """;
        var filtered = WorkshopRecipeJeiData.parse(
                ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "production/phantom.json"),
                JsonParser.parseString(conditionalJson),
                level.registryAccess(),
                ICondition.IContext.EMPTY);
        helper.assertTrue(filtered.isEmpty(),
                "Workshop recipe with unmet neoforge:item_exists condition must be filtered out");

        // Seasonal market trade retains its optional season tag for JEI display
        var trades = MarketTradeJeiData.loadAll(
                server.getResourceManager(),
                level.registryAccess(),
                ICondition.IContext.EMPTY);
        boolean hasSpringSpecial = trades.stream()
                .anyMatch(t -> t.season().map("Spring"::equals).orElse(false));
        boolean hasYearRound = trades.stream()
                .anyMatch(t -> t.season().isEmpty());
        helper.assertTrue(hasSpringSpecial && hasYearRound,
                "Expected both seasonal (Spring) and year-round market trades in JEI catalog");

        helper.succeed();
    }
}
