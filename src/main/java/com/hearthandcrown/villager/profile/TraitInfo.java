package com.hearthandcrown.villager.profile;

import com.hearthandcrown.api.model.Trait;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Behavior table for the 18 personality traits: mood, schedule shifts, speed and
 * social compatibility. Other villager/ai code reads traits only through this class.
 */
public final class TraitInfo {

    private static final Map<Trait, Trait> OPPOSITES = new EnumMap<>(Trait.class);
    private static final Map<Trait, Set<Trait>> LIKES = new EnumMap<>(Trait.class);
    private static final Map<Trait, Set<Trait>> DISLIKES = new EnumMap<>(Trait.class);

    static {
        opposite(Trait.EARLY_BIRD, Trait.NIGHT_OWL);
        opposite(Trait.WORKAHOLIC, Trait.LAZY);
        opposite(Trait.BRAVE, Trait.SHY);
        opposite(Trait.THRIFTY, Trait.GLUTTON);
        opposite(Trait.CHEERFUL, Trait.GRUMPY);
        opposite(Trait.CURIOUS, Trait.HOMEBODY);
        opposite(Trait.CHARMING, Trait.HOTHEADED);

        likes(Trait.CHEERFUL, Trait.CHARMING, Trait.ROMANTIC, Trait.CURIOUS);
        likes(Trait.CHARMING, Trait.CHEERFUL, Trait.ROMANTIC, Trait.SHY);
        likes(Trait.ROMANTIC, Trait.CHARMING, Trait.ROMANTIC, Trait.LOYAL);
        likes(Trait.LOYAL, Trait.LOYAL, Trait.BRAVE, Trait.WORKAHOLIC);
        likes(Trait.WORKAHOLIC, Trait.WORKAHOLIC, Trait.PERFECTIONIST, Trait.THRIFTY);
        likes(Trait.PERFECTIONIST, Trait.PERFECTIONIST, Trait.WORKAHOLIC);
        likes(Trait.BRAVE, Trait.BRAVE, Trait.LOYAL);
        likes(Trait.NATURE_LOVER, Trait.NATURE_LOVER, Trait.CURIOUS, Trait.EARLY_BIRD);
        likes(Trait.CURIOUS, Trait.CURIOUS, Trait.CHARMING, Trait.NATURE_LOVER);
        likes(Trait.HOMEBODY, Trait.HOMEBODY, Trait.SHY, Trait.LOYAL);
        likes(Trait.GLUTTON, Trait.GLUTTON, Trait.CHEERFUL, Trait.LAZY);
        likes(Trait.LAZY, Trait.LAZY, Trait.GLUTTON);
        likes(Trait.SHY, Trait.SHY, Trait.HOMEBODY);
        likes(Trait.NIGHT_OWL, Trait.NIGHT_OWL);
        likes(Trait.EARLY_BIRD, Trait.EARLY_BIRD);

        dislikes(Trait.HOTHEADED, Trait.HOTHEADED, Trait.GRUMPY, Trait.PERFECTIONIST);
        dislikes(Trait.GRUMPY, Trait.CHEERFUL, Trait.LAZY, Trait.HOTHEADED);
        dislikes(Trait.WORKAHOLIC, Trait.LAZY);
        dislikes(Trait.PERFECTIONIST, Trait.LAZY);
        dislikes(Trait.THRIFTY, Trait.GLUTTON);
        dislikes(Trait.SHY, Trait.HOTHEADED);
        dislikes(Trait.LOYAL, Trait.HOTHEADED);
    }

    private TraitInfo() {
    }

    /** Mood points a trait adds to the villager's resting happiness. */
    public static float baseMood(Trait trait) {
        return switch (trait) {
            case CHEERFUL -> 10f;
            case GRUMPY -> -10f;
            case CHARMING -> 3f;
            case HOTHEADED -> -3f;
            default -> 0f;
        };
    }

    /** Hours the villager's whole day is shifted (negative = earlier). */
    public static int scheduleShiftHours(Trait trait) {
        return switch (trait) {
            case EARLY_BIRD -> -2;
            case NIGHT_OWL -> 2;
            default -> 0;
        };
    }

    /** Extra (or fewer) work hours per day. */
    public static int extraWorkHours(Trait trait) {
        return switch (trait) {
            case WORKAHOLIC -> 2;
            case LAZY -> -2;
            default -> 0;
        };
    }

    /** Multiplier for walking speed. */
    public static float speedMultiplier(Trait trait) {
        return switch (trait) {
            case LAZY -> 0.92f;
            case WORKAHOLIC -> 1.05f;
            default -> 1f;
        };
    }

    /** Brave villagers fight back instead of fleeing. */
    public static boolean fightsBack(List<Trait> traits) {
        return traits.contains(Trait.BRAVE) || traits.contains(Trait.HOTHEADED);
    }

    /**
     * Affinity change per friendly chat between two villagers, -6..+6. Used by the social graph (#22).
     */
    public static int chatAffinity(List<Trait> a, List<Trait> b) {
        int score = 1;
        for (Trait ta : a) {
            for (Trait tb : b) {
                if (LIKES.getOrDefault(ta, Set.of()).contains(tb)) score += 1;
                if (DISLIKES.getOrDefault(ta, Set.of()).contains(tb)) score -= 2;
                if (OPPOSITES.get(ta) == tb) score -= 1;
            }
        }
        return Math.max(-6, Math.min(6, score));
    }

    public static boolean conflicts(Trait a, Trait b) {
        return a == b || OPPOSITES.get(a) == b;
    }

    /** Rolls 2-3 traits that never contain opposites. */
    public static List<Trait> roll(RandomSource random) {
        int count = random.nextFloat() < 0.35f ? 3 : 2;
        return rollInto(new ArrayList<>(), count, random);
    }

    /** Fills {@code traits} with random non-conflicting traits until it has {@code count}. */
    public static List<Trait> rollInto(List<Trait> traits, int count, RandomSource random) {
        Trait[] all = Trait.values();
        int guard = 0;
        while (traits.size() < count && guard++ < 100) {
            Trait candidate = all[random.nextInt(all.length)];
            if (traits.stream().noneMatch(t -> conflicts(t, candidate))) {
                traits.add(candidate);
            }
        }
        return traits;
    }

    private static void opposite(Trait a, Trait b) {
        OPPOSITES.put(a, b);
        OPPOSITES.put(b, a);
    }

    private static void likes(Trait trait, Trait... liked) {
        LIKES.computeIfAbsent(trait, t -> EnumSet.noneOf(Trait.class)).addAll(List.of(liked));
    }

    private static void dislikes(Trait trait, Trait... disliked) {
        DISLIKES.computeIfAbsent(trait, t -> EnumSet.noneOf(Trait.class)).addAll(List.of(disliked));
    }
}
