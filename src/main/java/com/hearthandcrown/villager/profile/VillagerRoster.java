package com.hearthandcrown.villager.profile;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * World-wide store of every TownVillager profile (living and dead), saved with the overworld.
 * This is the single source of truth for villager identity; entities look themselves up here.
 */
public final class VillagerRoster extends SavedData {

    private static final String FILE_ID = "hearthandcrown_villagers";

    private final Map<UUID, VillagerProfile> profiles = new LinkedHashMap<>();

    public static VillagerRoster get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(VillagerRoster::new, VillagerRoster::load, null), FILE_ID);
    }

    public Optional<VillagerProfile> find(UUID villagerId) {
        return Optional.ofNullable(profiles.get(villagerId));
    }

    public VillagerProfile add(VillagerProfile profile) {
        profiles.put(profile.getVillagerId(), profile);
        setDirty();
        return profile;
    }

    public Collection<VillagerProfile> all() {
        return Collections.unmodifiableCollection(profiles.values());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        profiles.values().forEach(p -> list.add(p.save()));
        tag.put("Villagers", list);
        return tag;
    }

    private static VillagerRoster load(CompoundTag tag, HolderLookup.Provider registries) {
        VillagerRoster roster = new VillagerRoster();
        for (Tag t : tag.getList("Villagers", Tag.TAG_COMPOUND)) {
            VillagerProfile p = VillagerProfile.load((CompoundTag) t);
            roster.profiles.put(p.getVillagerId(), p);
        }
        return roster;
    }
}
