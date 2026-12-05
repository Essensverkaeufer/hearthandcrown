package com.hearthandcrown.production;

import com.hearthandcrown.worldsim.VillageSeasons.Season;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

final class PreservedFoods {
    private static final TagKey<Item> PRESERVED = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("hearthandcrown", "needs/preserved_food"));

    private PreservedFoods() {}

    static boolean isPreserved(ItemStack stack) {
        return stack.is(PRESERVED);
    }

    static boolean expedited(Season season, Set<Item> lowStock) {
        return season == Season.WINTER
                || lowStock.stream().anyMatch(item -> item.getDefaultInstance().has(DataComponents.FOOD));
    }
}
