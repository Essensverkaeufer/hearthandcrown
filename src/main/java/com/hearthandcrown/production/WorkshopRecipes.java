package com.hearthandcrown.production;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.hearthandcrown.api.model.RoomType;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = "hearthandcrown")
public final class WorkshopRecipes extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<RecipeManager, WorkshopRecipes> CATALOGS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static final com.mojang.serialization.Codec<java.util.Optional<WorkshopRecipe>> CONDITIONAL =
            net.neoforged.neoforge.common.conditions.ConditionalOps.createConditionalCodec(WorkshopRecipe.CODEC);
    private final DynamicOps<JsonElement> ops;
    private volatile Map<ResourceLocation, WorkshopRecipe> recipes = Map.of();

    private WorkshopRecipes(DynamicOps<JsonElement> ops) {
        super(new Gson(), "production");
        this.ops = ops;
    }

    @SubscribeEvent
    public static void registerReloadListener(AddReloadListenerEvent event) {
        // ConditionalOps: recipes for modpack goods carry neoforge:conditions and are skipped without the mod (#106).
        var catalog = new WorkshopRecipes(new net.neoforged.neoforge.common.conditions.ConditionalOps<>(
                event.getRegistryAccess().createSerializationContext(JsonOps.INSTANCE), event.getConditionContext()));
        CATALOGS.put(event.getServerResources().getRecipeManager(), catalog);
        event.addListener(catalog);
    }

    public static Map<ResourceLocation, WorkshopRecipe> atStation(MinecraftServer server, RoomType station) {
        WorkshopRecipes catalog = CATALOGS.get(server.getRecipeManager());
        if (catalog == null) {
            return Map.of();
        }

        Map<ResourceLocation, WorkshopRecipe> matching = new TreeMap<>();
        catalog.recipes.forEach((id, recipe) -> {
            if (recipe.station() == station) {
                matching.put(id, recipe);
            }
        });
        return Collections.unmodifiableMap(matching);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, WorkshopRecipe> loaded = new TreeMap<>();
        resources.forEach((id, json) -> CONDITIONAL.parse(ops, json)
                .ifError(error -> LOGGER.error("Invalid workshop recipe {}: {}", id, error.message()))
                .result().flatMap(java.util.function.Function.identity()).ifPresent(recipe -> loaded.put(id, recipe)));
        recipes = Collections.unmodifiableMap(loaded);
        LOGGER.info("Loaded {} workshop recipes", loaded.size());
    }
}
