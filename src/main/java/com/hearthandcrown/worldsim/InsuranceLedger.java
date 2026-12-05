package com.hearthandcrown.worldsim;

import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class InsuranceLedger extends SavedData {
    private static final int DATA_VERSION = 1;
    private static final int HISTORY_LIMIT = 12;

    enum Cause {
        FIRE("fire", 8),
        FLOOD("flood", 12);

        final String key;
        final int cost;

        Cause(String key, int cost) {
            this.key = key;
            this.cost = cost;
        }
    }

    record Payout(Cause cause, long incident, long day, int emeralds) {}

    static final class Policy {
        boolean enabled;
        long fireRepairDue = -1;
        final List<Payout> payouts = new ArrayList<>();

        boolean covered(Cause cause, long incident) {
            return payouts.stream().anyMatch(payout -> payout.cause() == cause && payout.incident() == incident);
        }
    }

    final Map<UUID, Policy> policies = new HashMap<>();

    static InsuranceLedger get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(InsuranceLedger::new, InsuranceLedger::load), "hearthandcrown_disaster_insurance");
    }

    void setEnabled(UUID village, boolean enabled) {
        var policy = policies.computeIfAbsent(village, ignored -> new Policy());
        if (policy.enabled != enabled) {
            policy.enabled = enabled;
            setDirty();
        }
    }

    void record(Policy policy, Payout payout) {
        policy.payouts.add(payout);
        if (policy.payouts.size() > HISTORY_LIMIT) {
            policy.payouts.removeFirst();
        }
        setDirty();
    }

    static InsuranceLedger load(CompoundTag root, HolderLookup.Provider registries) {
        SavedDataMigration.migrate(root, DATA_VERSION, Map.of());
        var ledger = new InsuranceLedger();
        for (Tag entry : root.getList("VillagePolicies", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            if (!row.hasUUID("Village")) {
                continue;
            }
            var policy = new Policy();
            policy.enabled = row.getBoolean("Enabled");
            if (row.contains("FireRepairDue", Tag.TAG_LONG)) {
                policy.fireRepairDue = row.getLong("FireRepairDue");
            }
            for (Tag payment : row.getList("Payouts", Tag.TAG_COMPOUND)) {
                var payout = (CompoundTag) payment;
                try {
                    var cause = Cause.valueOf(payout.getString("Cause"));
                    policy.payouts.add(new Payout(cause, payout.getLong("Incident"), payout.getLong("Day"),
                            payout.getInt("Emeralds")));
                } catch (IllegalArgumentException ignored) {
                    // Ignore claims from unknown disaster types.
                }
            }
            ledger.policies.put(row.getUUID("Village"), policy);
        }
        return ledger;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var rows = new ListTag();
        policies.forEach((village, policy) -> {
            var row = new CompoundTag();
            row.putUUID("Village", village);
            row.putBoolean("Enabled", policy.enabled);
            row.putLong("FireRepairDue", policy.fireRepairDue);
            var payouts = new ListTag();
            for (var payout : policy.payouts) {
                var payment = new CompoundTag();
                payment.putString("Cause", payout.cause().name());
                payment.putLong("Incident", payout.incident());
                payment.putLong("Day", payout.day());
                payment.putInt("Emeralds", payout.emeralds());
                payouts.add(payment);
            }
            row.put("Payouts", payouts);
            rows.add(row);
        });
        root.put("VillagePolicies", rows);
        SavedDataMigration.writeVersion(root, DATA_VERSION);
        return root;
    }
}
