package com.hearthandcrown.compat.jei;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.production.WorkshopRecipe;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * JEI-independent loader for data-driven {@code production/*.json} workshop recipes (#304),
 * filtering out recipes whose {@code neoforge:conditions} do not hold.
 */
public final class WorkshopRecipeJeiData {

    public record WorkshopRecipeEntry(
            ResourceLocation id,
            RoomType station,
            List<ItemStack> inputs,
            ItemStack output,
            int workTicks
    ) {
    }

    private static final Codec<Optional<WorkshopRecipe>> CONDITIONAL_CODEC =
            ConditionalOps.createConditionalCodec(WorkshopRecipe.CODEC);

    private WorkshopRecipeJeiData() {
    }

    public static Optional<WorkshopRecipeEntry> parse(ResourceLocation id, JsonElement json,
                                                      HolderLookup.Provider registries,
                                                      ICondition.IContext context) {
        var ops = new ConditionalOps<>(registries.createSerializationContext(JsonOps.INSTANCE), context);
        return CONDITIONAL_CODEC.parse(ops, json)
                .result()
                .flatMap(opt -> opt)
                .filter(recipe -> !recipe.result().isEmpty())
                .flatMap(recipe -> {
                    List<ItemStack> inputs = new ArrayList<>();
                    for (SizedIngredient ing : recipe.ingredients()) {
                        ItemStack[] stacks = ing.getItems();
                        if (stacks.length > 0 && !stacks[0].isEmpty()) {
                            inputs.add(stacks[0].copy());
                        }
                    }
                    if (inputs.isEmpty()) {
                        return Optional.empty();
                    }
                    return Optional.of(new WorkshopRecipeEntry(
                            id,
                            recipe.station(),
                            List.copyOf(inputs),
                            recipe.result().copy(),
                            recipe.workTicks()
                    ));
                });
    }

    public static List<WorkshopRecipeEntry> loadAll(ResourceManager resourceManager,
                                                    HolderLookup.Provider registries,
                                                    ICondition.IContext context) {
        List<WorkshopRecipeEntry> entries = new ArrayList<>();
        Map<ResourceLocation, Resource> resources = resourceManager.listResources(
                "production",
                id -> id.getNamespace().equals(HearthAndCrownMod.MOD_ID) && id.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            try (var reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                parse(entry.getKey(), json, registries, context).ifPresent(entries::add);
            } catch (Exception ignored) {
                // Skip recipes whose optional modpack items or conditions fail to load
            }
        }
        entries.sort(Comparator.comparing((WorkshopRecipeEntry e) -> e.station().name())
                .thenComparing(e -> e.id().toString()));
        return List.copyOf(entries);
    }

    public static String formatStationHeader(RoomType station, int workTicks) {
        String raw = station.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        StringBuilder pretty = new StringBuilder(raw.length());
        boolean cap = true;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == ' ') {
                pretty.append(c);
                cap = true;
            } else {
                pretty.append(cap ? Character.toUpperCase(c) : c);
                cap = false;
            }
        }
        return pretty + " (" + Math.max(1, workTicks / 20) + "s)";
    }
}
