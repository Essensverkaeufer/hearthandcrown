package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.villager.social.Festivals;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Evening during a festival (#251): villagers gather at the festival spot and celebrate. Priority 6
 * so it takes the place of the ordinary evening chat.
 */
public final class FestivalGoal extends ScheduledGoal {

    @Nullable
    private BlockPos spot;
    private int celebrateIn;

    public FestivalGoal(TownVillager villager) {
        super(villager, Activity.SOCIAL);
    }

    @Override
    public boolean canUse() {
        if (!inActivity() || (villager.tickCount / 2 + villager.getId()) % 20 != 0) return false;
        if (HearthServices.worldSimOrStub().isSick(villager.getUUID())) return false;
        VillagerProfile p = profile().orElse(null);
        if (p == null) return false;
        spot = Festivals.active(level(), p.getVillageId())
                .map(f -> f.spot().offset(villager.getRandom().nextInt(7) - 3, 0, villager.getRandom().nextInt(7) - 3))
                .orElse(null);
        return spot != null;
    }

    @Override
    public boolean canContinueToUse() {
        return spot != null && inActivity() && !isStuck()
                && profile().flatMap(p -> Festivals.active(level(), p.getVillageId())).isPresent();
    }

    @Override
    public void start() {
        celebrateIn = 0;
    }

    @Override
    public void tick() {
        if (spot == null || !walkTo(spot, 2.5, 0.55)) return;
        if (--celebrateIn <= 0) {
            celebrateIn = 40;
            Festivals.celebrate(level(), villager);
        }
    }

    @Override
    public void stop() {
        super.stop();
        spot = null;
    }
}
