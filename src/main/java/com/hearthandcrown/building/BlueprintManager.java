package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages medieval blueprint definitions and active ghost construction sites for Builders.
 */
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

    private final List<BlueprintDefinition> catalog = new ArrayList<>();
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

    private void add(ResourceLocation id, String name, RoomType type, int tier, int w, int h, int d) {
        catalog.add(new BlueprintDefinition(id, name, type, tier, w, h, d));
    }

    public List<BlueprintDefinition> getCatalog() {
        return Collections.unmodifiableList(catalog);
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
