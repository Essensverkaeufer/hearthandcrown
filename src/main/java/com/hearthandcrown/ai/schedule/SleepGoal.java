package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Night: walk to the claimed bed and sleep in it until morning. Villagers without a bed
 * (no valid house yet) go to their home room or the village center and stay put.
 */
public class SleepGoal extends ScheduledGoal {

    @Nullable
    private BlockPos target;
    private int retryClaimIn;

    public SleepGoal(TownVillager villager) {
        super(villager, Activity.SLEEP);
        retryClaimIn = villager.getRandom().nextInt(200) + 1; // stagger (#116)
    }

    /** Sick villagers go to bed at the start of the evening (#73). */
    @Override
    protected boolean inActivity() {
        return super.inActivity() || (villager.getActivity() == Activity.SOCIAL && !villager.isBaby()
                && HearthServices.worldSimOrStub().isSick(villager.getUUID()));
    }

    @Override
    public boolean canUse() {
        if (!inActivity()) return false;
        if (--retryClaimIn > 0) return false;
        retryClaimIn = 200;
        target = findRestingPlace();
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return inActivity() && target != null && !isStuck();
    }

    @Override
    public void tick() {
        if (target == null || villager.isSleeping()) return;
        if (walkTo(target, isBed(target) ? 1.6 : 2.5, 0.55) && isBed(target) && !isOccupied(target)) {
            villager.startSleeping(target);
        }
    }

    @Override
    public void stop() {
        super.stop();
        if (villager.isSleeping()) villager.stopSleeping();
        target = null;
    }

    @Nullable
    private BlockPos findRestingPlace() {
        VillagerProfile p = profile().orElse(null);
        if (p == null || p.getVillageId() == null) return null;
        var buildings = HearthServices.buildingsOrStub();
        BlockPos bed = buildings.claimBed(p.getVillageId(), p.getVillagerId()).orElse(null);
        if (bed != null) return bed;
        return HearthServices.villagesOrStub().getVillage(level(), p.getVillageId())
                .map(v -> v.centerPos()).orElse(null);
    }

    private boolean isBed(BlockPos pos) {
        return level().getBlockState(pos).is(BlockTags.BEDS);
    }

    private boolean isOccupied(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        return state.hasProperty(BedBlock.OCCUPIED) && state.getValue(BedBlock.OCCUPIED);
    }
}
