package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * Rain shelter (#238): when rain falls on them, idle villagers and outdoor workers walk home and wait
 * under the roof. Indoor workshop workers, haulers, builders and defenders carry on.
 */
public final class ShelterGoal extends ScheduledGoal {

    private static final Set<ProfessionType> CARRY_ON = Set.of(ProfessionType.HAULER, ProfessionType.BUILDER,
            ProfessionType.GUARD, ProfessionType.ARCHER, ProfessionType.KNIGHT);
    @Nullable
    private BlockPos home;

    public ShelterGoal(TownVillager villager) {
        super(villager, Activity.WORK); // activity is checked by hand below
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if ((villager.tickCount / 2 + villager.getId()) % 10 != 0 || !shouldShelter()) return false; // even ticks only
        home = homeCenter();
        return home != null;
    }

    @Override
    public boolean canContinueToUse() {
        return home != null && villager.level().isRaining() && shouldShelterActivity();
    }

    @Override
    public void tick() {
        if (home != null && villager.level().canSeeSky(villager.blockPosition().above())) {
            walkTo(home, 1.5, 0.6); // keep walking until under a roof
        } else {
            villager.getNavigation().stop();
        }
    }

    @Override
    public void stop() {
        super.stop();
        home = null;
    }

    private boolean shouldShelter() {
        var level = villager.level();
        BlockPos head = villager.blockPosition().above();
        // Rain/snow falls here: raining, precipitation biome, open sky. (Vanilla isRainingAt also wants
        // the top block of the column, which fails under overhanging builds.)
        return level.isRaining() && level.getBiome(head).value().hasPrecipitation() && level.canSeeSky(head)
                && shouldShelterActivity();
    }

    private boolean shouldShelterActivity() {
        if (villager.isBaby() || villager.getActivity() == Activity.SLEEP) return false;
        VillagerProfile p = profile().orElse(null);
        if (p == null || CARRY_ON.contains(p.getProfession())) return false;
        if (villager.getActivity() != Activity.WORK || p.getProfession() == ProfessionType.UNEMPLOYED) return true;
        return p.getProfession().workplace().map(t -> t.isOutdoor()).orElse(true);
    }

    @Nullable
    private BlockPos homeCenter() {
        return HearthServices.buildingsOrStub().getHome(villager.getUUID()).filter(RoomInstance::valid).map(r -> new BlockPos(
                (r.minCorner().getX() + r.maxCorner().getX()) / 2, r.minCorner().getY(),
                (r.minCorner().getZ() + r.maxCorner().getZ()) / 2)).orElse(null);
    }
}
