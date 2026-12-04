package com.hearthandcrown.production;

import com.hearthandcrown.api.model.RoomType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;
import java.util.Locale;

/** The data needed to perform one batch at a workshop. */
public record WorkshopRecipe(RoomType station, List<SizedIngredient> ingredients,
                             ItemStack result, int workTicks) {
    private static final Codec<RoomType> STATION_CODEC = Codec.STRING.comapFlatMap(
            WorkshopRecipe::parseStation,
            station -> station.name().toLowerCase(Locale.ROOT));

    public static final Codec<WorkshopRecipe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            STATION_CODEC.fieldOf("station").forGetter(WorkshopRecipe::station),
            SizedIngredient.FLAT_CODEC.listOf(1, 16).fieldOf("ingredients").forGetter(WorkshopRecipe::ingredients),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(WorkshopRecipe::result),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("work_ticks").forGetter(WorkshopRecipe::workTicks)
    ).apply(instance, WorkshopRecipe::new));

    public WorkshopRecipe {
        ingredients = List.copyOf(ingredients);
        result = result.copy();
    }

    private static DataResult<RoomType> parseStation(String name) {
        try {
            return DataResult.success(RoomType.valueOf(name.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return DataResult.error(() -> "Unknown workshop station: " + name);
        }
    }

    @Override
    public ItemStack result() {
        return result.copy();
    }
}
