package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.worldsim.MarketDay;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Idle villagers gather at the market on market day (#240). Priority 8: only when no work, meal or
 * chat goal is running. Attending lifts the mood for a day.
 */
public final class MarketDayGoal extends ScheduledGoal {

    public static final ResourceLocation MARKET_DAY = ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "market_day");
    @Nullable
    private BlockPos spot;

    public MarketDayGoal(TownVillager villager) {
        super(villager, Activity.WORK);
    }

    @Override
    public boolean canUse() {
        if ((villager.tickCount / 2 + villager.getId()) % 20 != 0 || villager.isBaby()
                || villager.getActivity() == Activity.SLEEP || !MarketDay.isGatheringTime(level())) return false;
        VillagerProfile p = profile().orElse(null);
        if (p == null || p.getVillageId() == null) return false;
        spot = MarketDay.marketOf(p.getVillageId())
                .map(m -> m.offset(villager.getRandom().nextInt(7) - 3, 0, villager.getRandom().nextInt(7) - 3))
                .orElse(null);
        return spot != null;
    }

    @Override
    public boolean canContinueToUse() {
        return spot != null && MarketDay.isGatheringTime(level()) && !isStuck();
    }

    @Override
    public void tick() {
        if (walkTo(spot, 2.0, 0.5)) {
            HearthServices.villagerRegistryOrStub().setHappinessModifier(villager.getUUID(), MARKET_DAY, 4f, 24_000);
        }
    }

    @Override
    public void stop() {
        super.stop();
        spot = null;
    }
}
