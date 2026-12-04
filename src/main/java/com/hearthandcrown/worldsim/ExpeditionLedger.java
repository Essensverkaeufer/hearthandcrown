package com.hearthandcrown.worldsim;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class ExpeditionLedger extends SavedData {
    final Map<UUID, Party> parties = new HashMap<>();

    static ExpeditionLedger get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(ExpeditionLedger::new, ExpeditionLedger::load), "hearthandcrown_expeditions");
    }

    static final class Party {
        final UUID id;
        final UUID village;
        final String destination;
        final long arrival;
        final List<CompoundTag> travelers;
        final List<ItemStack> rewards;
        final boolean recruit;
        boolean returned;

        Party(UUID id, UUID village, String destination, long arrival, List<CompoundTag> travelers,
              List<ItemStack> rewards, boolean recruit, boolean returned) {
            this.id = id;
            this.village = village;
            this.destination = destination;
            this.arrival = arrival;
            this.travelers = new ArrayList<>(travelers);
            this.rewards = new ArrayList<>(rewards);
            this.recruit = recruit;
            this.returned = returned;
        }
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var stored = new ListTag();
        for (Party party : parties.values()) {
            var row = new CompoundTag();
            row.putUUID("Id", party.id);
            row.putUUID("Village", party.village);
            row.putString("Destination", party.destination);
            row.putLong("Arrival", party.arrival);
            row.putBoolean("Recruit", party.recruit);
            row.putBoolean("Returned", party.returned);
            var travelers = new ListTag();
            travelers.addAll(party.travelers);
            row.put("Travelers", travelers);
            var rewards = new ListTag();
            for (ItemStack stack : party.rewards) {
                if (!stack.isEmpty()) {
                    rewards.add(stack.save(registries));
                }
            }
            row.put("Rewards", rewards);
            stored.add(row);
        }
        root.put("Parties", stored);
        return root;
    }

    private static ExpeditionLedger load(CompoundTag root, HolderLookup.Provider registries) {
        var ledger = new ExpeditionLedger();
        for (Tag tag : root.getList("Parties", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            if (!row.hasUUID("Id") || !row.hasUUID("Village")) {
                continue;
            }
            List<CompoundTag> travelers = new ArrayList<>();
            for (Tag entry : row.getList("Travelers", Tag.TAG_COMPOUND)) {
                if (entry instanceof CompoundTag entity && entity.hasUUID("UUID")) {
                    travelers.add(entity);
                }
            }
            List<ItemStack> rewards = new ArrayList<>();
            for (Tag entry : row.getList("Rewards", Tag.TAG_COMPOUND)) {
                ItemStack.parse(registries, entry).ifPresent(rewards::add);
            }
            var party = new Party(row.getUUID("Id"), row.getUUID("Village"), row.getString("Destination"),
                    row.getLong("Arrival"), travelers, rewards, row.getBoolean("Recruit"),
                    row.getBoolean("Returned"));
            ledger.parties.put(party.village, party);
        }
        return ledger;
    }
}
