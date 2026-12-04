package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Performs each eligible morning assessment once per claimed household. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class TownTaxes extends SavedData {
    private static final long DAY = 24_000;
    private static final long MORNING_TICKS = 1_000;
    private final Map<UUID, Long> lastCollected = new HashMap<>();

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        long time = level.getDayTime();
        if (time >= 0 && time % DAY < MORNING_TICKS && level.getGameTime() % 100 == 0) {
            for (var village : VillageSavedData.get(level).allVillages()) {
                HearthServices.economyOrStub().collectTaxes(village.villageId());
            }
        }
    }

    public static int collect(ServerLevel level, UUID villageId) {
        var village = HearthServices.villagesOrStub().getVillage(level, villageId);
        long time = level.getDayTime();
        if (village.isEmpty() || time < 0 || time % DAY >= MORNING_TICKS) {
            return 0;
        }
        long worldDay = time / DAY;
        TownTaxes ledger = level.getDataStorage().computeIfAbsent(
                new Factory<>(TownTaxes::new, TownTaxes::load), "hearthandcrown_household_taxes");
        Map<UUID, List<HouseholdTaxes.Resident>> households = new HashMap<>();
        var citizens = HearthServices.villagerRegistryOrStub();
        for (var profile : citizens.getVillagers(villageId)) {
            if (citizens.isAway(profile.getVillagerId())) {
                continue;
            }
            HearthServices.buildingsOrStub().getHome(profile.getVillagerId())
                    .filter(room -> room.valid() && room.villageId().equals(villageId))
                    .map(RoomInstance::roomId)
                    .ifPresent(household -> households.computeIfAbsent(household, id -> new ArrayList<>())
                            .add(new HouseholdTaxes.Resident(profile.getTier(), profile.getHappiness())));
        }

        List<UUID> collected = new ArrayList<>();
        long total = 0;
        for (var household : households.entrySet()) {
            UUID id = household.getKey();
            var result = HouseholdTaxes.collect(worldDay, ledger.lastCollected.getOrDefault(id, -1L),
                    HouseholdTaxes.Schedule.DAILY, household.getValue());
            if (result.isPresent()) {
                total += result.orElseThrow().emeralds();
                collected.add(id);
            }
        }
        if (collected.isEmpty() || total > Integer.MAX_VALUE - (long) village.orElseThrow().treasuryEmeralds()) {
            return 0;
        }
        // The shared service currently exposes a read-only treasury snapshot.
        // Use the charter's existing deposit operation for the actual credit.
        if (total > 0 && !VillageSavedData.get(level).depositEmeralds(villageId, (int) total)) {
            return 0;
        }
        collected.forEach(id -> ledger.lastCollected.put(id, worldDay));
        ledger.setDirty();
        return (int) total;
    }

    private static TownTaxes load(CompoundTag root, HolderLookup.Provider registries) {
        TownTaxes ledger = new TownTaxes();
        for (Tag tag : root.getList("Households", Tag.TAG_COMPOUND)) {
            if (tag instanceof CompoundTag row && row.hasUUID("Id") && row.contains("Day", Tag.TAG_LONG)) {
                ledger.lastCollected.put(row.getUUID("Id"), row.getLong("Day"));
            }
        }
        return ledger;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        ListTag rows = new ListTag();
        lastCollected.forEach((id, day) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("Id", id);
            row.putLong("Day", day);
            rows.add(row);
        });
        root.put("Households", rows);
        return root;
    }
}
