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
     * Supply one authoritative observation per game tick. Missing ticks restart the
     * qualifying period because the villager's needs were not observed in that time.
     * Use the level's elapsed game time so sleep and time commands cannot skip the wait.
     */
    public static Promotion observe(CitizenTier tier, Assessment assessment, long gameTick,
                                    Optional<Progress> previous) {
        if (gameTick < 0) {
            throw new IllegalArgumentException("Game tick must be nonnegative");
        }
        if (tier == CitizenTier.NOBLE || !assessment.qualifiesForPromotion()) {
            return new Promotion(Optional.empty(), Optional.empty());
        }

        long since = previous.filter(progress -> progress.tier() == tier
                        && gameTick >= progress.lastObservedTick()
                        && gameTick - progress.lastObservedTick() <= 1)
                .map(Progress::qualifiedSince)
                .orElse(gameTick);
        if (gameTick - since >= TICKS_PER_DAY) {
            return new Promotion(Optional.empty(), Optional.of(tier.next()));
        }
        return new Promotion(Optional.of(new Progress(tier, since, gameTick)), Optional.empty());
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

    public record Progress(CitizenTier tier, long qualifiedSince, long lastObservedTick) {
        public Progress {
            Objects.requireNonNull(tier);
            if (qualifiedSince < 0 || lastObservedTick < qualifiedSince) {
                throw new IllegalArgumentException("Invalid promotion progress ticks");
            }
        }
    }

    public record Promotion(Optional<Progress> progress, Optional<CitizenTier> newTier) {}
}
