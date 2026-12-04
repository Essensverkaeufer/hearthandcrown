package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageEconomy;
import com.hearthandcrown.production.Storage;
import com.hearthandcrown.production.WorkshopStorage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Builds the {@link VillageEconomy} overview for the Town Ledger (#104). */
final class VillageEconomyReport {

    static final int TOP_STOCK = 5;

    private VillageEconomyReport() {
    }

    static VillageEconomy build(ServerLevel level, UUID villageId) {
        long worldDay = level.getDayTime() / 24_000L;
        long[] last = TownTaxes.lastIncome(level, villageId);
        return new VillageEconomy(TownTaxes.expectedDaily(villageId, worldDay), (int) last[1], last[0],
                topStock(level, villageId), unmetNeeds(villageId), workers(villageId));
    }

    private static List<ItemStack> topStock(ServerLevel level, UUID villageId) {
        Map<Item, Integer> counts = new HashMap<>();
        var buildings = HearthServices.buildingsOrStub();
        for (RoomType type : List.of(RoomType.WAREHOUSE, RoomType.MARKET)) {
            for (var room : buildings.getRooms(villageId, type)) {
                for (Storage storage : WorkshopStorage.chests(level, room)) {
                    for (int i = 0; i < storage.getContainerSize(); i++) {
                        ItemStack s = storage.getItem(i);
                        if (!s.isEmpty()) counts.merge(s.getItem(), s.getCount(), Integer::sum);
                    }
                }
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<Item, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(TOP_STOCK)
                .map(e -> new ItemStack(e.getKey(), e.getValue()))
                .toList();
    }

    private static Map<CitizenTier, Integer> unmetNeeds(UUID villageId) {
        Map<CitizenTier, Integer> out = new EnumMap<>(CitizenTier.class);
        for (IVillagerProfile p : HearthServices.villagerRegistryOrStub().getVillagers(villageId)) {
            if (!p.getUnmetNeeds().isEmpty()) out.merge(p.getTier(), 1, Integer::sum);
        }
        return out;
    }

    private static Map<RoomType, Integer> workers(UUID villageId) {
        Map<RoomType, Integer> out = new EnumMap<>(RoomType.class);
        var buildings = HearthServices.buildingsOrStub();
        for (IVillagerProfile p : HearthServices.villagerRegistryOrStub().getVillagers(villageId)) {
            buildings.getWorkplace(p.getVillagerId()).ifPresent(room -> out.merge(room.type(), 1, Integer::sum));
        }
        return out;
    }
}
