package com.hearthandcrown.economy;

import com.hearthandcrown.api.model.CitizenTier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Softens unmet-needs unhappiness (#224): no penalty during a new village's first 3 days, and a
 * per-tier cap afterwards so peasants are not crushed while a young town builds its first chains.
 */
final class NeedsGrace extends SavedData {

    static final long GRACE_TICKS = 3 * 24_000L;

    /** Village id -> game time it was first observed by the economy. */
    private final Map<UUID, Long> firstSeen = new HashMap<>();

    static NeedsGrace get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(NeedsGrace::new, NeedsGrace::load), "hearthandcrown_needs_grace");
    }

    boolean inGrace(UUID village, long now) {
        Long seen = firstSeen.get(village);
        if (seen == null) {
            firstSeen.put(village, now);
            setDirty();
            return true;
        }
        return now - seen < GRACE_TICKS;
    }

    /** Largest mood penalty unmet needs may cause for each tier. */
    static float cap(CitizenTier tier) {
        return switch (tier) {
            case PEASANT -> 20f;
            case ARTISAN -> 30f;
            case BURGHER -> 40f;
            case NOBLE -> 50f;
        };
    }

    /** Mood effect for a needs satisfaction score (0-100, 75 = neutral). */
    static float mood(float satisfaction, CitizenTier tier, boolean grace) {
        float delta = satisfaction - 75f;
        if (delta >= 0) return delta;
        return grace ? 0f : Math.max(delta, -cap(tier));
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        firstSeen.forEach((id, t) -> all.putLong(id.toString(), t));
        root.put("FirstSeen", all);
        return root;
    }

    private static NeedsGrace load(CompoundTag root, HolderLookup.Provider registries) {
        NeedsGrace g = new NeedsGrace();
        CompoundTag all = root.getCompound("FirstSeen");
        for (String k : all.getAllKeys()) {
            try {
                g.firstSeen.put(UUID.fromString(k), all.getLong(k));
            } catch (IllegalArgumentException ignored) {
                // skip
            }
        }
        return g;
    }
}
