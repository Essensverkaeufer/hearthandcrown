package com.hearthandcrown.api.model;

import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * Economy overview of one village for the Town Ledger (#104).
 *
 * @param expectedDailyTax  emeralds one day of taxes would bring in right now
 * @param lastTaxIncome     emeralds of the last collection
 * @param lastTaxDay        world day of the last collection, -1 if never
 * @param topStock          up to 5 most stocked items across warehouse and market storage
 * @param unmetNeedsByTier  number of villagers per tier with at least one unmet need
 * @param workersByWorkshop number of villagers working at each workshop room type
 */
public record VillageEconomy(int expectedDailyTax, int lastTaxIncome, long lastTaxDay, List<ItemStack> topStock,
                             Map<CitizenTier, Integer> unmetNeedsByTier, Map<RoomType, Integer> workersByWorkshop) {

    public static final VillageEconomy EMPTY = new VillageEconomy(0, 0, -1, List.of(), Map.of(), Map.of());
}
