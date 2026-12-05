package com.hearthandcrown.economy;

import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Village-local price pressure. Positive balances reflect net purchases by players. */
final class MarketPriceMemory extends SavedData {
    private static final int DATA_VERSION = 1;
    private static final int MAX_PRESSURE = 64;
    private static final int DECAY_CUTOFF_DAYS = 12;

    private final Map<Key, Balance> balances = new HashMap<>();
    private long lastPrunedDay = Long.MIN_VALUE;

    static MarketPriceMemory get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(MarketPriceMemory::new, MarketPriceMemory::load), "hearthandcrown_market_prices");
    }

    static long day(ServerLevel level) {
        return Math.floorDiv(level.getServer().overworld().getDayTime(), 24_000L);
    }

    MerchantOffer quote(UUID village, long day, MarketStalls.Trade trade, int used, int max, int bond) {
        prune(day);
        var payment = trade.payment();
        var result = trade.result().copy();
        boolean emeraldCost = payment.itemStack().is(Items.EMERALD);
        boolean emeraldResult = result.is(Items.EMERALD);
        int bondAdjustment = MerchantTrading.priceDiff(payment.count(), bond);
        int marketAdjustment = 0;
        if (emeraldCost && !emeraldResult) {
            marketAdjustment = adjustment(village, result, day, payment.count());
        } else if (emeraldResult && !emeraldCost) {
            int payout = result.getCount() + adjustment(village, payment.itemStack(), day, result.getCount());
            result.setCount(Math.clamp(payout, 1, result.getMaxStackSize()));
        }
        var offer = new MerchantOffer(payment, java.util.Optional.empty(), result, used, max, 0, 0);
        offer.setSpecialPriceDiff(bondAdjustment + marketAdjustment);
        return offer;
    }

    void record(UUID village, long day, MerchantOffer offer) {
        prune(day);
        var paid = offer.getCostA();
        var received = offer.getResult();
        if (paid.is(Items.EMERALD) && !received.is(Items.EMERALD)) {
            record(village, received, day, received.getCount());
        } else if (received.is(Items.EMERALD) && !paid.is(Items.EMERALD)) {
            record(village, paid, day, -paid.getCount());
        }
    }

    private int adjustment(UUID village, ItemStack good, long day, int base) {
        int pressure = pressure(key(village, good), day);
        return Integer.signum(pressure) * Math.round(base * Math.abs(pressure) / (2f * MAX_PRESSURE));
    }

    private void record(UUID village, ItemStack good, long day, int delta) {
        var key = key(village, good);
        var previous = balances.get(key);
        long effectiveDay = previous == null ? day : Math.max(day, previous.day());
        int adjusted = Math.clamp(pressure(key, effectiveDay) + delta, -MAX_PRESSURE, MAX_PRESSURE);
        if (adjusted == 0) {
            balances.remove(key);
        } else {
            balances.put(key, new Balance(effectiveDay, adjusted));
        }
        setDirty();
    }

    private static Key key(UUID village, ItemStack good) {
        return new Key(village, BuiltInRegistries.ITEM.getKey(good.getItem()));
    }

    private int pressure(Key key, long day) {
        var balance = balances.get(key);
        return balance == null ? 0 : balance.at(day);
    }

    private void prune(long day) {
        if (day > lastPrunedDay) {
            lastPrunedDay = day;
            if (balances.values().removeIf(balance -> balance.at(day) == 0)) {
                setDirty();
            }
        }
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var rows = new ListTag();
        balances.forEach((key, balance) -> {
            var row = new CompoundTag();
            row.putUUID("Village", key.village());
            row.putString("Item", key.item().toString());
            row.putLong("Day", balance.day());
            row.putInt("Volume", balance.volume());
            rows.add(row);
        });
        root.put("Prices", rows);
        SavedDataMigration.writeVersion(root, DATA_VERSION);
        return root;
    }

    static MarketPriceMemory load(CompoundTag root, HolderLookup.Provider registries) {
        SavedDataMigration.migrate(root, DATA_VERSION, Map.of());
        var memory = new MarketPriceMemory();
        for (Tag item : root.getList("Prices", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) item;
            var id = ResourceLocation.tryParse(row.getString("Item"));
            int volume = Math.clamp(row.getInt("Volume"), -MAX_PRESSURE, MAX_PRESSURE);
            if (row.hasUUID("Village") && id != null && volume != 0) {
                memory.balances.put(new Key(row.getUUID("Village"), id), new Balance(row.getLong("Day"), volume));
            }
        }
        return memory;
    }

    private record Key(UUID village, ResourceLocation item) {}

    private record Balance(long day, int volume) {
        int at(long laterDay) {
            long elapsed = Math.clamp(laterDay - day, 0, DECAY_CUTOFF_DAYS);
            int remaining = volume;
            for (long i = 0; i < elapsed && remaining != 0; i++) {
                remaining = remaining * 2 / 3;
            }
            return remaining;
        }
    }
}
