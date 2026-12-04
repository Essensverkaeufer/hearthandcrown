package com.hearthandcrown.compat;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Unified NeoForge item tags bridging vanilla and Modrinth modpack items into
 * Hearth & Crown citizen needs and workshop recipes.
 */
public final class HearthTags {
    public static final TagKey<Item> TIER1_FOOD = itemTag("needs/tier1_food");
    public static final TagKey<Item> TIER2_FOOD = itemTag("needs/tier2_food");
    public static final TagKey<Item> TIER3_FOOD = itemTag("needs/tier3_food");
    public static final TagKey<Item> TIER4_LUXURY_FOOD = itemTag("needs/tier4_luxury_food");
    public static final TagKey<Item> TAVERN_DRINK = itemTag("needs/tavern_drink");

    public static final TagKey<Item> SMELTABLE_ORE = itemTag("workplace/smeltable_ore");
    public static final TagKey<Item> LUMBER_LOG = itemTag("workplace/lumber_log");
    public static final TagKey<Item> APOTHECARY_HERB = itemTag("workplace/apothecary_herb");

    private HearthTags() {
    }

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, path));
    }
}
