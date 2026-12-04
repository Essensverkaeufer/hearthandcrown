package com.hearthandcrown.building;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads data-driven room requirements from data/hearthandcrown/rooms/*.json.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public class RoomRequirementsManager extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<RoomType, RoomRequirements> LOADED = new EnumMap<>(RoomType.class);

    public RoomRequirementsManager() {
        super(GSON, "rooms");
    }

    public static RoomRequirements get(RoomType type) {
        return LOADED.getOrDefault(type, RoomRequirements.forType(type));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        LOADED.clear();
        for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
            try {
                String path = entry.getKey().getPath().toUpperCase(Locale.ROOT);
                RoomType type = RoomType.valueOf(path);
                JsonObject json = GsonHelper.convertToJsonObject(entry.getValue(), "room");

                int minArea = GsonHelper.getAsInt(json, "min_floor_area", 9);
                int maxArea = GsonHelper.getAsInt(json, "max_floor_area", 256);
                int tierScore = GsonHelper.getAsInt(json, "tier_score", 1);
                int capacity = GsonHelper.getAsInt(json, "capacity", 2);

                List<RoomRequirements.BlockRequirement> reqs = new ArrayList<>();
                JsonArray arr = GsonHelper.getAsJsonArray(json, "required_blocks", new JsonArray());
                for (JsonElement el : arr) {
                    JsonObject obj = el.getAsJsonObject();
                    int count = GsonHelper.getAsInt(obj, "count", 1);
                    String label = GsonHelper.getAsString(obj, "label", "Block");
                    if (obj.has("block")) {
                        ResourceLocation blockId = ResourceLocation.parse(GsonHelper.getAsString(obj, "block"));
                        Block block = BuiltInRegistries.BLOCK.get(blockId);
                        reqs.add(RoomRequirements.BlockRequirement.ofBlock(label, count, block));
                    } else if (obj.has("tag")) {
                        ResourceLocation tagId = ResourceLocation.parse(GsonHelper.getAsString(obj, "tag"));
                        TagKey<Block> tag = TagKey.create(Registries.BLOCK, tagId);
                        reqs.add(RoomRequirements.BlockRequirement.ofTag(label, count, tag));
                    }
                }
                LOADED.put(type, new RoomRequirements(minArea, maxArea, tierScore, capacity, List.copyOf(reqs)));
            } catch (Exception e) {
                HearthAndCrownMod.LOGGER.warn("Failed to parse room requirement {}: {}", entry.getKey(), e.getMessage());
            }
        }
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new RoomRequirementsManager());
    }
}
