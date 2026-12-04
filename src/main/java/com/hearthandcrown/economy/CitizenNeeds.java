package com.hearthandcrown.economy;

import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.NeedEvaluation;
import com.hearthandcrown.api.model.NeedStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/** Evaluates needs independently of the villager profile and its persistence. */
public final class CitizenNeeds {
    public static final int PROMOTION_THRESHOLD = 80;
    public static final long TICKS_PER_DAY = 24_000L;

    private CitizenNeeds() {}

    /**
     * Housing uses the validated room's tier, with zero meaning no valid room.
     * Drink, safety and luxury are supply or access scores on a 0–100 scale.
     * Luxury is first required at Artisan, where it represents basic goods.
     */
    public static Assessment evaluate(CitizenTier tier, int housingTier, int distinctFoods,
                                      int drink, int safety, int luxury) {
        if (housingTier < 0 || distinctFoods < 0) {
            throw new IllegalArgumentException("Invalid housing tier or food variety");
        }
        int level = tier.getLevel();
        int housing = Math.min(level, housingTier) * 100 / level;
        int food = Math.min(level, distinctFoods) * 100 / level;
        return new Assessment(housing, food, drink, safety,
                tier == CitizenTier.PEASANT ? OptionalInt.empty() : OptionalInt.of(luxury));
    }

    /**
     * Supply one observation per sample interval. Missed observations restart the
     * qualifying period.
     * Use the level's elapsed game time so sleep and time commands cannot skip the wait.
     */
    public static Transition track(CitizenTier tier, Assessment assessment, long gameTick,
                                   long sampleInterval, Optional<Streak> previous) {
        if (gameTick < 0 || sampleInterval < 1 || sampleInterval >= TICKS_PER_DAY) {
            throw new IllegalArgumentException("Invalid game tick or observation interval");
        }
        int direction = 0;
        if (tier != CitizenTier.NOBLE && assessment.qualifiesForPromotion()) {
            direction = 1;
        } else if (tier != CitizenTier.PEASANT && assessment.happiness() < 40) {
            direction = -1;
        }
        if (direction == 0) {
            return new Transition(Optional.empty(), Optional.empty());
        }
        int observedDirection = direction;
        long since = previous.filter(streak -> streak.tier() == tier && streak.direction() == observedDirection
                        && gameTick >= streak.lastObservedTick()
                        && gameTick - streak.lastObservedTick() <= sampleInterval)
                .map(Streak::qualifiedSince)
                .orElse(gameTick);
        var streak = Optional.of(new Streak(tier, direction, since, gameTick));
        if (gameTick - since >= (direction > 0 ? TICKS_PER_DAY : 2 * TICKS_PER_DAY)) {
            CitizenTier next = direction > 0 ? tier.next() : CitizenTier.values()[tier.ordinal() - 1];
            return new Transition(streak, Optional.of(next));
        }
        return new Transition(streak, Optional.empty());
    }

    private static void requireScore(int score) {
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("Need scores must be between 0 and 100");
        }
    }

    public record Assessment(int housing, int food, int drink, int safety, OptionalInt luxury) {
        public Assessment {
            requireScore(housing);
            requireScore(food);
            requireScore(drink);
            requireScore(safety);
            Objects.requireNonNull(luxury).ifPresent(CitizenNeeds::requireScore);
        }

        public float happiness() {
            return (housing + food + drink + safety + luxury.orElse(0)) / (luxury.isPresent() ? 5f : 4f);
        }

        public boolean qualifiesForPromotion() {
            return housing >= PROMOTION_THRESHOLD && food >= PROMOTION_THRESHOLD
                    && drink >= PROMOTION_THRESHOLD && safety >= PROMOTION_THRESHOLD
                    && luxury.orElse(100) >= PROMOTION_THRESHOLD;
        }

        public NeedEvaluation toEvaluation(CitizenTier tier) {
            List<NeedStatus> needs = new ArrayList<>(List.of(
                    new NeedStatus("housing", housing / 100f, true),
                    new NeedStatus("food", food / 100f, true),
                    new NeedStatus("drink", drink / 100f, true),
                    new NeedStatus("safety", safety / 100f, true)));
            luxury.ifPresent(score -> needs.add(new NeedStatus("luxury", score / 100f, false)));
            return new NeedEvaluation(happiness(), tier != CitizenTier.NOBLE && qualifiesForPromotion(),
                    List.copyOf(needs));
        }
    }

    public record Streak(CitizenTier tier, int direction, long qualifiedSince, long lastObservedTick) {
        public Streak {
            Objects.requireNonNull(tier);
            if (qualifiedSince < 0 || lastObservedTick < qualifiedSince || Math.abs(direction) != 1) {
                throw new IllegalArgumentException("Invalid tier observation streak");
            }
        }
    }

    public record Transition(Optional<Streak> streak, Optional<CitizenTier> newTier) {}
}
