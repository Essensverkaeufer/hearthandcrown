package com.hearthandcrown.economy;

import com.hearthandcrown.api.model.CitizenTier;

import java.util.Objects;
import java.util.Optional;

/** Tax rules for a household. The charter applies the amount and collection day together. */
public final class HouseholdTaxes {
    private static final float MINIMUM_HAPPINESS = 50;

    private HouseholdTaxes() {}

    public enum Schedule {
        DAILY(1), WEEKLY(7);

        private final int days;

        Schedule(int days) {
            this.days = days;
        }
    }

    /**
     * Calculate a morning collection using the current absolute world day. Pass -1
     * for a household that has never been collected. A due result with zero emeralds
     * still records the collection day.
     */
    public static Optional<Collection> collect(long worldDay, long lastCollectionDay,
                                               Schedule schedule, Iterable<Resident> residents) {
        if (worldDay < 0 || lastCollectionDay < -1) {
            throw new IllegalArgumentException("Invalid tax collection day");
        }
        if (worldDay <= lastCollectionDay || worldDay % schedule.days != 0) {
            return Optional.empty();
        }

        int emeralds = 0;
        for (Resident resident : residents) {
            if (resident.happiness() >= MINIMUM_HAPPINESS) {
                int contribution = (int) (resident.tier().getBaseDailyTax() * resident.happiness() / 100);
                emeralds = Math.addExact(emeralds, contribution);
            }
        }
        return Optional.of(new Collection(worldDay, emeralds));
    }

    public record Resident(CitizenTier tier, float happiness) {
        public Resident {
            Objects.requireNonNull(tier);
            if (!Float.isFinite(happiness) || happiness < 0 || happiness > 100) {
                throw new IllegalArgumentException("Happiness must be between 0 and 100");
            }
        }
    }

    public record Collection(long worldDay, int emeralds) {}
}
