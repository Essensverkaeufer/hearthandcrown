package com.hearthandcrown.core;

import net.minecraft.nbt.CompoundTag;

import java.util.Map;

/**
 * Lightweight NBT DataVersion migration helper for mod SavedData files.
 * Legacy tags without "DataVersion" default to version 0 and are upgraded sequentially
 * to {@code targetVersion} before fields are read.
 */
public final class SavedDataMigration {

    public static final String KEY_DATA_VERSION = "DataVersion";

    @FunctionalInterface
    public interface Step {
        void upgrade(CompoundTag tag);
    }

    private SavedDataMigration() {
    }

    public static void writeVersion(CompoundTag tag, int version) {
        tag.putInt(KEY_DATA_VERSION, version);
    }

    public static int readVersion(CompoundTag tag) {
        return tag.contains(KEY_DATA_VERSION) ? tag.getInt(KEY_DATA_VERSION) : 0;
    }

    /**
     * Upgrades {@code tag} in place from its stored version (0 if absent) up to {@code targetVersion}.
     * Each entry in {@code migrations} maps version {@code v} to the step upgrading {@code v -> v + 1}.
     *
     * @return the resulting version after migration
     */
    public static int migrate(CompoundTag tag, int targetVersion, Map<Integer, Step> migrations) {
        int version = readVersion(tag);
        while (version < targetVersion) {
            Step step = migrations.get(version);
            if (step != null) {
                step.upgrade(tag);
            }
            version++;
            writeVersion(tag, version);
        }
        return version;
    }
}
