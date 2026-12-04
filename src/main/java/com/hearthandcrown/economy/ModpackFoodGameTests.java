package com.hearthandcrown.economy;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class ModpackFoodGameTests {
    private ModpackFoodGameTests() {}

    @GameTest(template = "test_floor")
    public static void vanillaAndOptionalMarketFoodsResolve(GameTestHelper helper) {
        tagged(helper, Items.APPLE, "tier1_food");
        tagged(helper, Items.COOKED_CHICKEN, "tier2_food");
        tagged(helper, Items.PUMPKIN_PIE, "tier3_food");
        tagged(helper, Items.GOLDEN_CARROT, "tier4_food");
        tagged(helper, Items.LEATHER, "tier2_luxury");
        tagged(helper, Items.GOLD_INGOT, "tier3_luxury");
        tagged(helper, Items.CAKE, "tier4_luxury");
        tagged(helper, Items.GOLDEN_APPLE, "tier4_luxury_food");
        tagged(helper, Items.HONEY_BOTTLE, "tavern_drink");

        optionalTrade(helper, "farmersdelight:egg_sandwich", "tier1_food");
        optionalTrade(helper, "bakery:strawberry_cake_slice", "tier3_luxury");
        optionalTrade(helper, "brewery:beer_wheat", "tavern_drink");
        optionalTrade(helper, "vinery:noir_wine", "tier4_luxury");
        optionalTrade(helper, "meadow:cheese_slice", "tier2_food");
        helper.succeed();
    }

    private static void tagged(GameTestHelper helper, Item item, String path) {
        var tag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("hearthandcrown", "needs/" + path));
        helper.assertTrue(item.getDefaultInstance().is(tag), "Missing " + item + " from " + tag.location());
    }

    private static void optionalTrade(GameTestHelper helper, String itemName, String tag) {
        var id = ResourceLocation.parse(itemName);
        boolean installed = BuiltInRegistries.ITEM.containsKey(id);
        var trade = ResourceLocation.fromNamespaceAndPath("hearthandcrown", itemName.replace(':', '_'));
        helper.assertTrue(MarketStalls.hasTrade(helper.getLevel(), trade) == installed,
                "Unexpected market availability for " + id);
        if (installed) {
            tagged(helper, BuiltInRegistries.ITEM.get(id), tag);
        }
    }
}
