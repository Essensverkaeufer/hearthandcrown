package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.villager.TownVillager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Villagers who are not fighting the fire get away from burning blocks (#73). Priority 0: above
 * panic (priority 1). Firefighters work from 6 blocks away, outside the danger radius, and a
 * running bucket-brigade goal (also priority 0) is never interrupted.
 */
public final class FleeFireGoal extends Goal {

    static final int DANGER_RADIUS = 4;
    private final TownVillager villager;
    @Nullable
    private Vec3 safeSpot;

    public FleeFireGoal(TownVillager villager) {
        this.villager = villager;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (villager.tickCount % 10 != 0 || !(villager.level() instanceof ServerLevel level)) return false;
        if (!HearthServices.worldSimOrStub().isFireNear(level, villager.blockPosition(), DANGER_RADIUS)) return false;
        BlockPos fire = nearestFire(level, villager.blockPosition());
        if (fire == null) return false;
        safeSpot = escape(villager, Vec3.atCenterOf(fire));
        return safeSpot != null;
    }

    @Override
    public boolean canContinueToUse() {
        return safeSpot != null && !villager.getNavigation().isDone();
    }

    @Override
    public void start() {
        // safeSpot was chosen because a path to it exists
    }

    /** First reachable spot 8 blocks away from the fire: straight away, then angled, then sideways. */
    @Nullable
    private static Vec3 escape(TownVillager villager, Vec3 fire) {
        Vec3 away = villager.position().subtract(fire).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0E-4) away = new Vec3(1, 0, 0);
        away = away.normalize();
        for (double angle : new double[]{0, 35, -35, 70, -70, 110, -110}) {
            double rad = Math.toRadians(angle);
            Vec3 dir = new Vec3(away.x * Math.cos(rad) - away.z * Math.sin(rad), 0, away.x * Math.sin(rad) + away.z * Math.cos(rad));
            Vec3 target = villager.position().add(dir.scale(8));
            var path = villager.getNavigation().createPath(BlockPos.containing(target), 1);
            if (path != null && path.canReach()) {
                villager.getNavigation().moveTo(path, 0.75);
                return target;
            }
        }
        return null;
    }

    @Override
    public void stop() {
        safeSpot = null;
    }

    @Nullable
    static BlockPos nearestFire(ServerLevel level, BlockPos at) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-DANGER_RADIUS, -2, -DANGER_RADIUS),
                at.offset(DANGER_RADIUS, 2, DANGER_RADIUS))) {
            if (level.getBlockState(p).is(BlockTags.FIRE)) {
                double d = p.distSqr(at);
                if (d < bestDist) {
                    bestDist = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }
}
