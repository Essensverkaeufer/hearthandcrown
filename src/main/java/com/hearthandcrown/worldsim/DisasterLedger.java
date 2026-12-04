package com.hearthandcrown.worldsim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class DisasterLedger extends SavedData {
    record Illness(UUID village, long expires) {}
    final Map<UUID, Long> nextCheck = new HashMap<>();
    final Map<UUID, BlockPos> fires = new HashMap<>();
    final Map<UUID, Illness> sick = new HashMap<>();

    static DisasterLedger get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(DisasterLedger::new, DisasterLedger::load), "hearthandcrown_disasters");
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var calendar = new ListTag();
        nextCheck.forEach((village, due) -> {
            var row = new CompoundTag();
            row.putUUID("Village", village);
            row.putLong("Due", due);
            calendar.add(row);
        });
        root.put("Calendar", calendar);
        var burning = new ListTag();
        fires.forEach((village, origin) -> {
            var row = new CompoundTag();
            row.putUUID("Village", village);
            row.put("Origin", NbtUtils.writeBlockPos(origin));
            burning.add(row);
        });
        root.put("Fires", burning);
        var illnesses = new ListTag();
        sick.forEach((citizen, illness) -> {
            var row = new CompoundTag();
            row.putUUID("Citizen", citizen);
            row.putUUID("Village", illness.village());
            row.putLong("Expires", illness.expires());
            illnesses.add(row);
        });
        root.put("Illnesses", illnesses);
        return root;
    }

    private static DisasterLedger load(CompoundTag root, HolderLookup.Provider registries) {
        var ledger = new DisasterLedger();
        for (Tag tag : root.getList("Calendar", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            if (row.hasUUID("Village")) {
                ledger.nextCheck.put(row.getUUID("Village"), row.getLong("Due"));
            }
        }
        for (Tag tag : root.getList("Fires", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            if (row.hasUUID("Village")) {
                NbtUtils.readBlockPos(row, "Origin").ifPresent(pos -> ledger.fires.put(row.getUUID("Village"), pos));
            }
        }
        for (Tag tag : root.getList("Illnesses", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            if (row.hasUUID("Citizen") && row.hasUUID("Village")) {
                ledger.sick.put(row.getUUID("Citizen"), new Illness(row.getUUID("Village"), row.getLong("Expires")));
            }
        }
        return ledger;
    }
}
