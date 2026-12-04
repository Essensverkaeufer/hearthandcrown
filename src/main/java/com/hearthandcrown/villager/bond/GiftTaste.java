package com.hearthandcrown.villager.bond;

import com.hearthandcrown.api.model.Trait;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** How much a villager likes a gift, based on their traits. */
public final class GiftTaste {

    public enum Reaction { LOVED, LIKED, NEUTRAL, DISLIKED }

    private static final Map<Trait, List<Item>> FAVORITES = Map.ofEntries(
            Map.entry(Trait.EARLY_BIRD, List.of(Items.BREAD, Items.HONEY_BOTTLE)),
            Map.entry(Trait.NIGHT_OWL, List.of(Items.GLOW_BERRIES, Items.LANTERN)),
            Map.entry(Trait.WORKAHOLIC, List.of(Items.IRON_INGOT, Items.COAL)),
            Map.entry(Trait.LAZY, List.of(Items.CAKE, Items.WHITE_WOOL)),
            Map.entry(Trait.BRAVE, List.of(Items.IRON_SWORD, Items.SHIELD)),
            Map.entry(Trait.SHY, List.of(Items.BOOK, Items.CANDLE)),
            Map.entry(Trait.ROMANTIC, List.of(Items.POPPY, Items.ROSE_BUSH, Items.DIAMOND)),
            Map.entry(Trait.THRIFTY, List.of(Items.EMERALD, Items.GOLD_INGOT)),
            Map.entry(Trait.GLUTTON, List.of(Items.CAKE, Items.PUMPKIN_PIE, Items.COOKIE, Items.COOKED_BEEF)),
            Map.entry(Trait.PERFECTIONIST, List.of(Items.DIAMOND, Items.AMETHYST_SHARD)),
            Map.entry(Trait.CHEERFUL, List.of(Items.SUNFLOWER, Items.COOKIE)),
            Map.entry(Trait.GRUMPY, List.of(Items.HONEY_BOTTLE, Items.COOKED_COD)),
            Map.entry(Trait.CHARMING, List.of(Items.EMERALD, Items.ALLIUM)),
            Map.entry(Trait.HOTHEADED, List.of(Items.BLAZE_POWDER, Items.IRON_SWORD)),
            Map.entry(Trait.LOYAL, List.of(Items.BONE, Items.APPLE)),
            Map.entry(Trait.CURIOUS, List.of(Items.SPYGLASS, Items.COMPASS, Items.MAP)),
            Map.entry(Trait.NATURE_LOVER, List.of(Items.OAK_SAPLING, Items.CORNFLOWER)),
            Map.entry(Trait.HOMEBODY, List.of(Items.CANDLE, Items.BREAD)));

    private static final List<Item> DISLIKED = List.of(Items.ROTTEN_FLESH, Items.POISONOUS_POTATO,
            Items.SPIDER_EYE, Items.DIRT, Items.COBBLESTONE, Items.GRAVEL);

    private GiftTaste() {
    }

    public static List<Item> favorites(List<Trait> traits) {
        List<Item> out = new ArrayList<>();
        for (Trait t : traits) {
            for (Item i : FAVORITES.getOrDefault(t, List.of())) {
                if (!out.contains(i)) out.add(i);
            }
        }
        return out;
    }

    public static Reaction react(List<Trait> traits, ItemStack gift) {
        if (gift.isEmpty() || DISLIKED.contains(gift.getItem())) return Reaction.DISLIKED;
        if (favorites(traits).contains(gift.getItem())) return Reaction.LOVED;
        if (traits.contains(Trait.NATURE_LOVER) && (gift.is(ItemTags.FLOWERS) || gift.is(ItemTags.SAPLINGS))) {
            return Reaction.LOVED;
        }
        if (gift.has(DataComponents.FOOD) || gift.is(ItemTags.FLOWERS)) return Reaction.LIKED;
        return Reaction.NEUTRAL;
    }

    public static int bondDelta(Reaction r) {
        return switch (r) {
            case LOVED -> 8;
            case LIKED -> 3;
            case NEUTRAL -> 1;
            case DISLIKED -> -5;
        };
    }
}
