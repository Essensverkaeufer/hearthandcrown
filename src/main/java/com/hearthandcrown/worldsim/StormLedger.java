package com.hearthandcrown.worldsim;

import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class StormLedger extends SavedData {
    private static final int DATA_VERSION = 1;
    long thunderSince = -1;
    final Set<UUID> flooded = new HashSet<>();

    static StormLedger get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(StormLedger::new, StormLedger::load),
                "hearthandcrown_storms");
    }

    private static StormLedger load(CompoundTag root, HolderLookup.Provider registries) {
        SavedDataMigration.migrate(root, DATA_VERSION, Map.of());
        var ledger = new StormLedger();
        if (root.contains("ThunderSince", Tag.TAG_LONG)) {
            ledger.thunderSince = root.getLong("ThunderSince");
        }
        for (Tag entry : root.getList("Flooded", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            if (row.hasUUID("Village")) {
                ledger.flooded.add(row.getUUID("Village"));
            }
        }
        return ledger;
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putLong("ThunderSince", thunderSince);
        var villages = new ListTag();
        for (UUID village : flooded) {
            var row = new CompoundTag();
            row.putUUID("Village", village);
            villages.add(row);
        }
        root.put("Flooded", villages);
        SavedDataMigration.writeVersion(root, DATA_VERSION);
        return root;
    }
}
