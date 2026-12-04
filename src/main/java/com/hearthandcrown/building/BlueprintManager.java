package com.hearthandcrown.building;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages data-driven medieval blueprint definitions ({@code data/<ns>/blueprints/*.json})
 * and active ghost construction sites for Builders.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public class BlueprintManager {

    public record BlueprintDefinition(
            ResourceLocation id,
            String displayName,
            RoomType roomType,
            int tier,
            int width,
            int height,
            int depth
    ) {
    }

    public record ConstructionSite(
            UUID siteId,
            UUID villageId,
            BlueprintDefinition blueprint,
            BlockPos origin,
            int blocksPlaced,
            int totalBlocks
    ) {
        public float progress() {
            return totalBlocks <= 0 ? 1.0f : (float) blocksPlaced / totalBlocks;
        }
    }

    private static final List<BlueprintDefinition> FALLBACK_CATALOG = List.of(
            new BlueprintDefinition(BlueprintDefinitionId("peasant_cottage"), "Peasant Cottage", RoomType.HOUSE_TIER_1, 1, 7, 6, 7),
            new BlueprintDefinition(BlueprintDefinitionId("artisan_townhouse"), "Artisan Townhouse", RoomType.HOUSE_TIER_2, 2, 9, 8, 9),
            new BlueprintDefinition(BlueprintDefinitionId("burgher_residence"), "Burgher Residence", RoomType.HOUSE_TIER_3, 3, 11, 10, 11),
            new BlueprintDefinition(BlueprintDefinitionId("noble_manor"), "Noble Manor", RoomType.MANOR, 4, 17, 13, 15),
            new BlueprintDefinition(BlueprintDefinitionId("village_warehouse"), "Village Warehouse", RoomType.WAREHOUSE, 1, 11, 7, 11),
            new BlueprintDefinition(BlueprintDefinitionId("market_square"), "Market Stall", RoomType.MARKET, 1, 7, 5, 7),
            new BlueprintDefinition(BlueprintDefinitionId("stone_bakery"), "Stone Bakery", RoomType.BAKERY, 2, 9, 7, 9),
            new BlueprintDefinition(BlueprintDefinitionId("wind_mill"), "Windmill", RoomType.MILL, 2, 9, 14, 9),
            new BlueprintDefinition(BlueprintDefinitionId("blacksmith_smithy"), "Blacksmith Smithy", RoomType.SMITHY, 2, 10, 7, 9),
            new BlueprintDefinition(BlueprintDefinitionId("riverside_sawmill"), "Sawmill", RoomType.SAWMILL, 1, 9, 6, 9),
            new BlueprintDefinition(BlueprintDefinitionId("oak_tavern"), "The Oak & Flagon Tavern", RoomType.TAVERN, 2, 13, 9, 11),
            new BlueprintDefinition(BlueprintDefinitionId("herbalist_apothecary"), "Apothecary", RoomType.APOTHECARY, 3, 9, 7, 9),
            new BlueprintDefinition(BlueprintDefinitionId("guard_barracks"), "Guard Barracks", RoomType.BARRACKS, 2, 13, 8, 11),
            new BlueprintDefinition(BlueprintDefinitionId("stone_chapel"), "Village Chapel", RoomType.CHAPEL, 3, 11, 12, 15),
            new BlueprintDefinition(BlueprintDefinitionId("town_hall"), "Town Hall", RoomType.TOWN_HALL, 3, 15, 13, 15)
    );

    private static volatile List<BlueprintDefinition> serverCatalog = FALLBACK_CATALOG;
    private static volatile List<BlueprintDefinition> clientCatalog = null;

    private final Map<UUID, List<ConstructionSite>> activeSites = new ConcurrentHashMap<>();

    public BlueprintManager() {
        registerDefaultCatalog();
    }

    private void registerDefaultCatalog() {
        add(BlueprintDefinitionId("peasant_cottage"), "Peasant Cottage", RoomType.HOUSE_TIER_1, 1, 7, 6, 7);
        add(BlueprintDefinitionId("artisan_townhouse"), "Artisan Townhouse", RoomType.HOUSE_TIER_2, 2, 9, 8, 9);
        add(BlueprintDefinitionId("burgher_residence"), "Burgher Residence", RoomType.HOUSE_TIER_3, 3, 11, 10, 11);
        add(BlueprintDefinitionId("noble_manor"), "Noble Manor", RoomType.MANOR, 4, 17, 13, 15);
        add(BlueprintDefinitionId("village_warehouse"), "Village Warehouse", RoomType.WAREHOUSE, 1, 11, 7, 11);
        add(BlueprintDefinitionId("market_square"), "Market Stall", RoomType.MARKET, 1, 7, 5, 7);
        add(BlueprintDefinitionId("stone_bakery"), "Stone Bakery", RoomType.BAKERY, 2, 9, 7, 9);
        add(BlueprintDefinitionId("wind_mill"), "Windmill", RoomType.MILL, 2, 9, 14, 9);
        add(BlueprintDefinitionId("blacksmith_smithy"), "Blacksmith Smithy", RoomType.SMITHY, 2, 10, 7, 9);
        add(BlueprintDefinitionId("riverside_sawmill"), "Sawmill", RoomType.SAWMILL, 1, 9, 6, 9);
        add(BlueprintDefinitionId("oak_tavern"), "The Oak & Flagon Tavern", RoomType.TAVERN, 2, 13, 9, 11);
        add(BlueprintDefinitionId("herbalist_apothecary"), "Apothecary", RoomType.APOTHECARY, 3, 9, 7, 9);
        add(BlueprintDefinitionId("guard_barracks"), "Guard Barracks", RoomType.BARRACKS, 2, 13, 8, 11);
        add(BlueprintDefinitionId("stone_chapel"), "Village Chapel", RoomType.CHAPEL, 3, 11, 12, 15);
        add(BlueprintDefinitionId("town_hall"), "Town Hall", RoomType.TOWN_HALL, 3, 15, 13, 15);
        add(BlueprintDefinitionId("farm_plot"), "Starter Farm Plot", RoomType.FARM, 1, 9, 4, 9);
    }

    private static ResourceLocation BlueprintDefinitionId(String path) {
        return ResourceLocation.fromNamespaceAndPath("hearthandcrown", "blueprints/" + path);
    }

    public List<BlueprintDefinition> getCatalog() {
        List<BlueprintDefinition> synced = clientCatalog;
        return synced != null ? synced : serverCatalog;
    }

    public static List<BlueprintDefinition> getServerCatalog() {
        return serverCatalog;
    }

    public static void setClientCatalog(List<BlueprintDefinition> catalog) {
        clientCatalog = (catalog == null || catalog.isEmpty()) ? null : List.copyOf(catalog);
    }

    public static void clearClientCatalog() {
        clientCatalog = null;
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new ReloadListener());
    }

    public static BlueprintDefinition parseJson(ResourceLocation fileId, JsonObject obj) {
        String displayName = obj.get("display_name").getAsString();
        RoomType roomType = RoomType.valueOf(obj.get("room_type").getAsString().toUpperCase(Locale.ROOT));
        int tier = obj.has("tier") ? obj.get("tier").getAsInt() : 1;
        ResourceLocation structureId = obj.has("structure")
                ? ResourceLocation.parse(obj.get("structure").getAsString())
                : ResourceLocation.fromNamespaceAndPath(fileId.getNamespace(), "blueprints/" + fileId.getPath());
        int w = obj.has("width") ? obj.get("width").getAsInt() : 7;
        int h = obj.has("height") ? obj.get("height").getAsInt() : 6;
        int d = obj.has("depth") ? obj.get("depth").getAsInt() : 7;
        return new BlueprintDefinition(structureId, displayName, roomType, tier, w, h, d);
    }

    public static void loadFromJsonMap(Map<ResourceLocation, JsonElement> files) {
        List<BlueprintDefinition> loaded = new ArrayList<>();
        files.forEach((id, element) -> {
            try {
                loaded.add(parseJson(id, element.getAsJsonObject()));
            } catch (RuntimeException e) {
                HearthAndCrownMod.LOGGER.warn("Invalid blueprint JSON {}: {}", id, e.getMessage());
            }
        });
        loaded.sort(Comparator.comparingInt(BlueprintDefinition::tier).thenComparing(BlueprintDefinition::displayName));
        serverCatalog = loaded.isEmpty() ? FALLBACK_CATALOG : List.copyOf(loaded);
        HearthAndCrownMod.LOGGER.info("Loaded {} data-driven blueprints", serverCatalog.size());
    }

    private static final class ReloadListener extends SimpleJsonResourceReloadListener {
        ReloadListener() {
            super(new Gson(), "blueprints");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            loadFromJsonMap(files);
        }
    }

    public ConstructionSite startSite(UUID villageId, BlueprintDefinition blueprint, BlockPos origin) {
        int estimatedBlocks = Math.max(20, (blueprint.width() * blueprint.depth()) + (blueprint.width() + blueprint.depth()) * 4);
        ConstructionSite site = new ConstructionSite(UUID.randomUUID(), villageId, blueprint, origin.immutable(), 0, estimatedBlocks);
        activeSites.computeIfAbsent(villageId, k -> new ArrayList<>()).add(site);
        return site;
    }

    public List<ConstructionSite> getActiveSites(UUID villageId) {
        return activeSites.getOrDefault(villageId, Collections.emptyList());
    }
}
