package com.hearthandcrown.worldsim;

import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Map;

final class SeasonCalendar extends SavedData {
    static final long SEASON_TICKS = 7 * 24_000L;
    private static final int DATA_VERSION = 1;
    private final long startedAt;

    SeasonCalendar(long startedAt) {
        this.startedAt = startedAt;
    }

    static SeasonCalendar get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(() -> {
            var calendar = new SeasonCalendar(level.getGameTime());
            calendar.setDirty();
            return calendar;
        }, SeasonCalendar::load), "hearthandcrown_seasons");
    }

    VillageSeasons.Season at(long gameTime) {
        return VillageSeasons.Season.values()[(int) (Math.max(0, gameTime - startedAt) / SEASON_TICKS % 4)];
    }

    static SeasonCalendar load(CompoundTag root, HolderLookup.Provider registries) {
        SavedDataMigration.migrate(root, DATA_VERSION, Map.of());
        return new SeasonCalendar(root.getLong("StartedAt"));
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putLong("StartedAt", startedAt);
        SavedDataMigration.writeVersion(root, DATA_VERSION);
        return root;
    }
}
