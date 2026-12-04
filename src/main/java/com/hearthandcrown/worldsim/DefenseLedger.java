package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.model.ProfessionType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class DefenseLedger extends SavedData {
    record Assignment(UUID village, ProfessionType role, List<BlockPos> patrol) {
        Assignment {
            patrol = List.copyOf(patrol);
        }
    }

    record Alarm(BlockPos rally, long expires) {}

    final Map<UUID, Assignment> assignments = new HashMap<>();
    final Map<UUID, Long> nextRaid = new HashMap<>();
    final Map<UUID, Alarm> alarms = new HashMap<>();

    static DefenseLedger get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(DefenseLedger::new, DefenseLedger::load), "hearthandcrown_defense");
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var trained = new ListTag();
        assignments.forEach((citizen, assignment) -> {
            var row = new CompoundTag();
            row.putUUID("Citizen", citizen);
            row.putUUID("Village", assignment.village());
            row.putString("Role", assignment.role().name());
            var patrol = new ListTag();
            for (BlockPos point : assignment.patrol()) {
                var location = new CompoundTag();
                location.put("Pos", NbtUtils.writeBlockPos(point));
                patrol.add(location);
            }
            row.put("Patrol", patrol);
            trained.add(row);
        });
        root.put("Assignments", trained);
        var raids = new ListTag();
        nextRaid.forEach((village, due) -> {
            var row = new CompoundTag();
            row.putUUID("Village", village);
            row.putLong("Due", due);
            raids.add(row);
        });
        root.put("Raids", raids);
        return root;
    }

    private static DefenseLedger load(CompoundTag root, HolderLookup.Provider registries) {
        var ledger = new DefenseLedger();
        for (Tag tag : root.getList("Assignments", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            if (!row.hasUUID("Citizen") || !row.hasUUID("Village")) {
                continue;
            }
            ProfessionType role;
            try {
                role = ProfessionType.valueOf(row.getString("Role"));
            } catch (IllegalArgumentException ex) {
                continue;
            }
            if (!VillageDefense.isDefenseRole(role)) {
                continue;
            }
            List<BlockPos> patrol = new ArrayList<>();
            for (Tag position : row.getList("Patrol", Tag.TAG_COMPOUND)) {
                NbtUtils.readBlockPos((CompoundTag) position, "Pos").ifPresent(patrol::add);
            }
            ledger.assignments.put(row.getUUID("Citizen"), new Assignment(row.getUUID("Village"), role, patrol));
        }
        for (Tag tag : root.getList("Raids", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            if (row.hasUUID("Village")) {
                ledger.nextRaid.put(row.getUUID("Village"), row.getLong("Due"));
            }
        }
        return ledger;
    }
}
