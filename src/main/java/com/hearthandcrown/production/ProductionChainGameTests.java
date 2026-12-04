package com.hearthandcrown.production;

import com.hearthandcrown.api.model.RoomType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tier 3-4 production chains with optional modpack goods (#106). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class ProductionChainGameTests {

    private ProductionChainGameTests() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("hearthandcrown", path);
    }

    @GameTest(template = "test_floor")
    public static void breweryMakesTheVanillaDrink(GameTestHelper helper) {
        var recipe = WorkshopRecipes.atStation(helper.getLevel().getServer(), RoomType.BREWERY).get(id("honey_drink"));
        helper.assertTrue(recipe != null, "honey_drink recipe missing");
        var in = new SimpleContainer(3);
        var out = new SimpleContainer(3);
        in.setItem(0, new ItemStack(Items.HONEYCOMB, 2));
        in.setItem(1, new ItemStack(Items.GLASS_BOTTLE, 2));
        helper.assertTrue(WorkshopCrafting.craft(in, out, recipe, false) == WorkshopCrafting.Result.CRAFTED, "not crafted");
        helper.assertTrue(out.getItem(0).is(Items.HONEY_BOTTLE), "expected a honey bottle, got " + out.getItem(0));
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void modpackRecipesSkipWithoutTheMod(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var kitchen = WorkshopRecipes.atStation(server, RoomType.KITCHEN);
        helper.assertTrue(kitchen.containsKey(id("golden_carrot")) && kitchen.containsKey(id("pumpkin_pie")),
                "vanilla kitchen chain missing: " + kitchen.keySet());
        // The GameTest server has no Farmer's Delight / Brewery / Vinery / Bakery: their recipes must be skipped, not broken.
        helper.assertTrue(!kitchen.containsKey(id("farmersdelight_beef_stew")), "conditional recipe loaded without its mod");
        var brewery = WorkshopRecipes.atStation(server, RoomType.BREWERY);
        helper.assertTrue(!brewery.containsKey(id("brewery_beer_wheat")) && !brewery.containsKey(id("vinery_noir_wine")),
                "conditional brewery recipes loaded without their mods");
        helper.succeed();
    }
}
