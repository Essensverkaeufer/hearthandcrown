package com.hearthandcrown.production;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.villager.VillagerModule;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class EconomySoakGameTests {
    private static final int DAYS = 10;
    private static final int MEALS_PER_DAY = 3;
    private static final int WHEAT_PER_MEAL = 4;

    private EconomySoakGameTests() {}

    @GameTest(template = "test_floor", timeoutTicks = 100)
    public static void villageBalancesProductionAndConsumptionOverTenDays(GameTestHelper helper) {
        var villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        var marketPosition = new BlockPos(2, 2, 3);
        helper.setBlock(marketPosition, Blocks.BARREL);
        var pantry = (Container) helper.getBlockEntity(marketPosition);
        pantry.setItem(0, new ItemStack(Items.BREAD, MEALS_PER_DAY));
        var market = helper.absolutePos(marketPosition);
        UUID village = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        var buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        buildings.registerOrUpdate(new RoomInstance(roomId, village, RoomType.MARKET, market, market, market, 1, 1, true));

        helper.runAfterDelay(3, () -> {
            try {
                var profile = villager.profile().orElseThrow();
                profile.setVillageId(village);
                var flourRecipe = recipe(helper, RoomType.MILL, "flour");
                var doughRecipe = recipe(helper, RoomType.BAKERY, "dough");
                var breadRecipe = recipe(helper, RoomType.BAKERY, "bread");
                var grain = new SimpleContainer(3);
                var flour = new SimpleContainer(3);
                var dough = new SimpleContainer(3);

                int harvested = 0;
                int baked = 0;
                int consumed = 0;
                int peakStock = 0;
                float minHappiness = 100;
                float maxHappiness = 0;
                long totalNanos = 0;
                long maxNanos = 0;
                for (int day = 1; day <= DAYS; day++) {
                    // Skip two harvests and catch up the following day. The initial reserve covers either outage.
                    int batches = switch (day) {
                        case 4, 8 -> 0;
                        case 5, 9 -> MEALS_PER_DAY * 2;
                        default -> MEALS_PER_DAY;
                    };
                    int harvest = batches * WHEAT_PER_MEAL;
                    long start = System.nanoTime();
                    if (harvest > 0) {
                        helper.assertTrue(grain.addItem(new ItemStack(Items.WHEAT, harvest)).isEmpty(),
                                "Harvest overflow on day " + day);
                        harvested += harvest;
                    }
                    for (int batch = 0; batch < batches * 2; batch++) {
                        craft(helper, grain, flour, flourRecipe);
                    }
                    for (int batch = 0; batch < batches; batch++) {
                        craft(helper, flour, dough, doughRecipe);
                        craft(helper, dough, pantry, breadRecipe);
                        baked++;
                    }

                    var needs = HearthServices.economyOrStub().evaluateVillagerNeeds(village, profile);
                    float happiness = needs.overallHappiness();
                    helper.assertTrue(happiness >= 0 && happiness <= 100, "Happiness out of range on day " + day);
                    helper.assertTrue(needs.needs().stream().anyMatch(need ->
                            need.needId().equals("food") && need.isSatisfied()), "Market bread was not counted on day " + day);
                    minHappiness = Math.min(minHappiness, happiness);
                    maxHappiness = Math.max(maxHappiness, happiness);

                    peakStock = Math.max(peakStock, pantry.countItem(Items.BREAD));
                    var served = pantry.removeItem(0, MEALS_PER_DAY);
                    helper.assertTrue(served.is(Items.BREAD) && served.getCount() == MEALS_PER_DAY,
                            "Meal shortage on day " + day);
                    consumed += served.getCount();
                    for (var inventory : List.of(grain, flour, dough, pantry)) {
                        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                            var stack = inventory.getItem(slot);
                            helper.assertTrue(stack.getCount() >= 0 && stack.getCount() <= stack.getMaxStackSize(),
                                    "Invalid stock on day " + day);
                        }
                    }
                    helper.assertTrue(grain.isEmpty() && flour.isEmpty() && dough.isEmpty(),
                            "Intermediate goods accumulated on day " + day);
                    helper.assertTrue(pantry.countItem(Items.BREAD) == (batches == 0 ? 0 : MEALS_PER_DAY),
                            "Bread reserve did not return to schedule on day " + day);
                    long elapsed = System.nanoTime() - start;
                    totalNanos += elapsed;
                    maxNanos = Math.max(maxNanos, elapsed);
                }

                double meanMs = totalNanos / (DAYS * 1_000_000.0);
                LogUtils.getLogger().info("Economy soak: {} days, {} wheat, {} bread baked, {} meals served, "
                                + "peak pantry {}, happiness {}–{}, {} ms/step mean, {} ms max",
                        DAYS, harvested, baked, consumed, peakStock, minHappiness, maxHappiness, meanMs,
                        maxNanos / 1_000_000.0);
                helper.assertTrue(harvested == 120 && baked == 30 && consumed == 30 && peakStock == 6,
                        "Unexpected ten-day wheat or bread balance");
                helper.assertTrue(meanMs < 50, "Simulated village economy step exceeded a tick on average: " + meanMs);
                helper.succeed();
            } finally {
                buildings.remove(village, roomId);
                villager.discard();
            }
        });
    }

    private static WorkshopRecipe recipe(GameTestHelper helper, RoomType room, String name) {
        return WorkshopRecipes.atStation(helper.getLevel().getServer(), room)
                .get(ResourceLocation.fromNamespaceAndPath("hearthandcrown", name));
    }

    private static void craft(GameTestHelper helper, Container input, Container output, WorkshopRecipe recipe) {
        helper.assertTrue(WorkshopCrafting.craft(input, output, recipe, false) == WorkshopCrafting.Result.CRAFTED,
                "Expected a successful grain-chain work cycle");
    }
}
