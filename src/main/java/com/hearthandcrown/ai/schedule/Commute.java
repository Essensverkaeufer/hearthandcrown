package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import net.minecraft.resources.ResourceLocation;

/**
 * Forgiving range logic (#20): villagers may work anywhere, but a long walk to work costs a
 * little morale. The first 30 seconds are free; after that -1 mood per extra 15 seconds,
 * capped at -8. Roads shorten the walk, so good streets fix it.
 */
public final class Commute {

    public static final ResourceLocation LONG_COMMUTE =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "long_commute");
    static final int FREE_SECONDS = 30;
    static final int SECONDS_PER_POINT = 15;
    static final float MAX_PENALTY = 8f;

    private Commute() {
    }

    public static float penalty(int seconds) {
        if (seconds <= FREE_SECONDS) return 0f;
        return Math.min(MAX_PENALTY, (float) Math.ceil((seconds - FREE_SECONDS) / (double) SECONDS_PER_POINT));
    }

    static void record(TownVillager villager, int seconds) {
        villager.setLastCommuteSeconds(seconds);
        float penalty = penalty(seconds);
        var registry = HearthServices.villagerRegistryOrStub();
        if (penalty > 0f) {
            registry.setHappinessModifier(villager.getUUID(), LONG_COMMUTE, -penalty, 24000);
        } else {
            registry.clearHappinessModifier(villager.getUUID(), LONG_COMMUTE);
        }
    }
}
