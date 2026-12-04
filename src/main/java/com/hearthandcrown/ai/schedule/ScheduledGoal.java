package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;

/**
 * Base for schedule goals: knows the villager's current {@link Activity}, profile and has a
 * forgiving "walk to" helper that re-plans periodically and gives up after repeated failures.
 */
public abstract class ScheduledGoal extends Goal {

    protected final TownVillager villager;
    private final Activity activity;
    @Nullable
    private BlockPos walkTarget;
    private int repathIn;
    private int failedPaths;

    protected ScheduledGoal(TownVillager villager, Activity activity) {
        this.villager = villager;
        this.activity = activity;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    protected boolean inActivity() {
        return villager.getActivity() == activity && !villager.isBaby() && villager.level() instanceof ServerLevel;
    }

    protected Optional<VillagerProfile> profile() {
        return villager.profile();
    }

    protected ServerLevel level() {
        return (ServerLevel) villager.level();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        villager.getNavigation().stop();
        walkTarget = null;
        failedPaths = 0;
    }

    /**
     * Walks towards {@code target}. Returns true once within {@code reach} blocks.
     * Call every tick; it only re-plans every 2 seconds.
     */
    protected boolean walkTo(BlockPos target, double reach, double speed) {
        if (isNear(target, reach)) {
            villager.getNavigation().stop();
            return true;
        }
        if (!target.equals(walkTarget)) {
            walkTarget = target;
            repathIn = 0;
            failedPaths = 0;
        }
        if (--repathIn <= 0 || villager.getNavigation().isDone()) {
            repathIn = 40;
            Path path = villager.getNavigation().createPath(target, 1);
            if (path == null || !villager.getNavigation().moveTo(path, speed)) {
                failedPaths++;
            }
        }
        return false;
    }

    /** Horizontal distance within {@code reach}, and at most 2 blocks above or below. */
    protected boolean isNear(BlockPos target, double reach) {
        double dx = villager.getX() - (target.getX() + 0.5);
        double dz = villager.getZ() - (target.getZ() + 0.5);
        return dx * dx + dz * dz <= reach * reach && Math.abs(villager.getY() - target.getY()) <= 2.0;
    }

    /** True if {@link #walkTo} has failed to find a route several times in a row. */
    protected boolean isStuck() {
        return failedPaths >= 5;
    }
}
