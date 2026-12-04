package com.hearthandcrown.economy;

import com.hearthandcrown.api.model.CitizenTier;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Counts food varieties available to a villager using Minecraft's loaded item tags. */
public final class NeedFoodTags {
    private static final TagKey<Item> TIER_1 = foodTag(1);
    private static final TagKey<Item> TIER_2 = foodTag(2);
    private static final TagKey<Item> TIER_3 = foodTag(3);
    private static final TagKey<Item> TIER_4 = foodTag(4);

    private NeedFoodTags() {}

    public static int countVarieties(CitizenTier tier, Iterable<ItemStack> availableFood) {
        TagKey<Item> tag = switch (tier) {
            case PEASANT -> TIER_1;
            case ARTISAN -> TIER_2;
            case BURGHER -> TIER_3;
            case NOBLE -> TIER_4;
        };
        Set<Item> distinctFoods = new HashSet<>();
        for (ItemStack stack : availableFood) {
            if (!stack.isEmpty() && stack.is(tag)) {
                distinctFoods.add(stack.getItem());
            }
        }
        return distinctFoods.size();
    }

    private static TagKey<Item> foodTag(int tier) {
        return TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("hearthandcrown", "needs/tier" + tier + "_food"));
    }
}
