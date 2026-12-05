package com.hearthandcrown.production;

import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.economy.CitizenNeeds;
import com.hearthandcrown.economy.NeedFoodTags;
import com.hearthandcrown.worldsim.VillageSeasons.Season;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class PreservedFoodGameTests {
    private PreservedFoodGameTests() {}

    @GameTest(template = "test_floor")
    public static void preservesLoadCraftAndFeedHigherTierCitizens(GameTestHelper helper) {
        var pantry = new ArrayList<ItemStack>();
        pantry.add(craft(helper, RoomType.KITCHEN, "preserved_dried_kelp", new ItemStack(Items.KELP, 3)));
        pantry.add(craft(helper, RoomType.KITCHEN, "preserved_smoked_cod",
                new ItemStack(Items.COD, 2), new ItemStack(Items.CHARCOAL)));
        pantry.add(craft(helper, RoomType.BAKERY, "preserved_cocoa_biscuits",
                new ItemStack(Items.WHEAT, 2), new ItemStack(Items.COCOA_BEANS)));
        pantry.add(craft(helper, RoomType.BREWERY, "honey_drink",
                new ItemStack(Items.HONEYCOMB), new ItemStack(Items.GLASS_BOTTLE)));
        helper.assertTrue(pantry.stream().allMatch(PreservedFoods::isPreserved),
                "Loaded workshop outputs must count as preserves");
        for (var tier : List.of(CitizenTier.ARTISAN, CitizenTier.BURGHER)) {
            int varieties = NeedFoodTags.countVarieties(tier, pantry);
            helper.assertTrue(CitizenNeeds.evaluate(tier, 4, varieties, 100, 100, 100).food() == 100,
                    "The preserved pantry must meet the food need for " + tier);
        }
        helper.assertTrue(NeedFoodTags.countVarieties(CitizenTier.NOBLE, pantry) > 0,
                "Preserves must also contribute to Noble food variety");
        helper.assertTrue(PreservedFoods.expedited(Season.WINTER, Set.of())
                        && PreservedFoods.expedited(Season.SUMMER, Set.of(Items.BREAD))
                        && !PreservedFoods.expedited(Season.SUMMER, Set.of(Items.COAL)),
                "Preserving must speed up during winter or a food shortage only");
        helper.succeed();
    }

    private static ItemStack craft(GameTestHelper helper, RoomType room, String name, ItemStack... ingredients) {
        var recipe = WorkshopRecipes.atStation(helper.getLevel().getServer(), room)
                .get(ResourceLocation.fromNamespaceAndPath("hearthandcrown", name));
        helper.assertTrue(recipe != null, "Missing " + name);
        var output = new SimpleContainer(1);
        helper.assertTrue(WorkshopCrafting.craft(new SimpleContainer(ingredients), output, recipe, false)
                        == WorkshopCrafting.Result.CRAFTED, "Could not craft " + name);
        return output.getItem(0);
    }
}
