package com.hearthandcrown.economy;

import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class GuildContractLedger extends SavedData {
    private static final int DATA_VERSION = 1;

    enum Offer {
        BREAD(Items.BREAD, 32, 12),
        TOOLS(Items.IRON_PICKAXE, 16, 32);

        final Item item;
        final int count;
        final int emeralds;

        Offer(Item item, int count, int emeralds) {
            this.item = item;
            this.count = count;
            this.emeralds = emeralds;
        }
    }

    enum Status { ACTIVE, FULFILLED, EXPIRED }

    record Contract(Offer offer, long deadline, Status status) {}

    private final Map<UUID, Contract> contracts = new HashMap<>();

    static GuildContractLedger get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(GuildContractLedger::new, GuildContractLedger::load), "hearthandcrown_guild_contracts");
    }

    Contract contract(UUID village) {
        return contracts.get(village);
    }

    void put(UUID village, Contract contract) {
        contracts.put(village, contract);
        setDirty();
    }

    static GuildContractLedger load(CompoundTag root, HolderLookup.Provider registries) {
        SavedDataMigration.migrate(root, DATA_VERSION, Map.of());
        var ledger = new GuildContractLedger();
        for (Tag entry : root.getList("Contracts", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            if (!row.hasUUID("Village") || !row.contains("Deadline", Tag.TAG_LONG)) {
                continue;
            }
            try {
                var offer = Offer.valueOf(row.getString("Offer"));
                var status = Status.valueOf(row.getString("Status"));
                ledger.contracts.put(row.getUUID("Village"), new Contract(offer, row.getLong("Deadline"), status));
            } catch (IllegalArgumentException ignored) {
                // A definition removed by an update is replaced at the next check.
            }
        }
        return ledger;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var rows = new ListTag();
        contracts.forEach((village, contract) -> {
            var row = new CompoundTag();
            row.putUUID("Village", village);
            row.putString("Offer", contract.offer().name());
            row.putLong("Deadline", contract.deadline());
            row.putString("Status", contract.status().name());
            rows.add(row);
        });
        root.put("Contracts", rows);
        SavedDataMigration.writeVersion(root, DATA_VERSION);
        return root;
    }
}
