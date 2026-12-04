package com.hearthandcrown.worldsim;

import com.hearthandcrown.ai.schedule.Activity;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.task.IVillagerGoalProvider;
import com.hearthandcrown.villager.TownVillager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Items;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Adds combat, alarm and patrol behavior through the shared villager hook. */
final class DefenseGoals implements IVillagerGoalProvider {
    @Override
    public void addGoals(PathfinderMob villager, GoalSelector goals, GoalSelector targets, IVillagerProfile profile) {
        if (villager.level() instanceof ServerLevel level && level == level.getServer().overworld()) {
            goals.addGoal(0, new Combat(level, villager, profile));
            goals.addGoal(1, new AlarmResponse(level, villager, profile));
            goals.addGoal(2, new Patrol(level, villager, profile));
        }
    }

    private abstract static class DefenseGoal extends Goal {
        final ServerLevel level;
        final PathfinderMob mob;
        final IVillagerProfile profile;

        DefenseGoal(ServerLevel level, PathfinderMob mob, IVillagerProfile profile) {
            this.level = level;
            this.mob = mob;
            this.profile = profile;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        DefenseLedger.Assignment assignment() {
            return DefenseLedger.get(level).assignments.get(profile.getVillagerId());
        }

        ProfessionType role() {
            var assignment = assignment();
            return assignment == null ? profile.getProfession() : assignment.role();
        }

        boolean available() {
            return mob.isAlive() && !mob.isBaby()
                    && !HearthServices.villagerRegistryOrStub().isAway(profile.getVillagerId());
        }

        UUID village() {
            var assignment = assignment();
            if (assignment == null && mob instanceof com.hearthandcrown.villager.TownVillager tv) {
                UUID own = tv.profile().map(p -> p.getVillageId()).orElse(null);
                if (own != null) return own;
            }
            return assignment == null ? HearthServices.buildingsOrStub().getHome(profile.getVillagerId())
                    .map(room -> room.villageId()).or(() -> HearthServices.villagesOrStub()
                            .getNearestVillage(level, mob.blockPosition(), 128).map(town -> town.villageId()))
                    .orElse(null) : assignment.village();
        }

        void navigate(BlockPos at, double speed) {
            mob.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, speed);
        }

        @Override public void stop() {
            mob.getNavigation().stop();
        }
    }

    private static final class Combat extends DefenseGoal {
        private LivingEntity enemy;
        private int cooldown;

        Combat(ServerLevel level, PathfinderMob mob, IVillagerProfile profile) {
            super(level, mob, profile);
        }

        @Override public boolean canUse() {
            if (!available() || !VillageDefense.isDefenseRole(role())) {
                return false;
            }
            enemy = level.getEntitiesOfClass(Monster.class, mob.getBoundingBox().inflate(16), LivingEntity::isAlive)
                    .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
            return enemy != null;
        }

        @Override public boolean canContinueToUse() {
            return enemy != null && enemy.isAlive() && available() && VillageDefense.isDefenseRole(role())
                    && mob.distanceToSqr(enemy) <= 24 * 24;
        }

        @Override public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override public void tick() {
            ProfessionType role = role();
            mob.getLookControl().setLookAt(enemy, 30, 30);
            if (cooldown > 0) {
                cooldown--;
            }
            double distance = mob.distanceToSqr(enemy);
            boolean ranged = role == ProfessionType.ARCHER;
            double range = ranged ? 14 * 14 : 4;
            if (distance > range || !mob.hasLineOfSight(enemy)) {
                if (mob.tickCount % 10 == 0) {
                    mob.getNavigation().moveTo(enemy, 0.65);
                }
            } else {
                mob.getNavigation().stop();
                if (cooldown == 0) {
                    if (ranged) {
                        shoot();
                    } else {
                        mob.swing(InteractionHand.MAIN_HAND);
                        enemy.hurt(mob.damageSources().mobAttack(mob), role == ProfessionType.KNIGHT ? 7 : 4);
                    }
                    cooldown = ranged ? 35 : 22;
                }
            }
        }

        private void shoot() {
            var arrow = ProjectileUtil.getMobArrow(mob, Items.ARROW.getDefaultInstance(), 1,
                    Items.BOW.getDefaultInstance());
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            double dx = enemy.getX() - mob.getX();
            double dz = enemy.getZ() - mob.getZ();
            double dy = enemy.getY(0.35) - arrow.getY() + Math.sqrt(dx * dx + dz * dz) * 0.15;
            arrow.shoot(dx, dy, dz, 1.5f, 4f);
            level.addFreshEntity(arrow);
        }

        @Override public void stop() {
            super.stop();
            enemy = null;
        }
    }

    private static final class AlarmResponse extends DefenseGoal {
        private BlockPos destination;

        AlarmResponse(ServerLevel level, PathfinderMob mob, IVillagerProfile profile) {
            super(level, mob, profile);
        }

        private DefenseLedger.Alarm alarm() {
            var alarm = DefenseLedger.get(level).alarms.get(village());
            return alarm != null && alarm.expires() > level.getGameTime() ? alarm : null;
        }

        @Override public boolean canUse() {
            if (!available()) {
                return false;
            }
            var alarm = alarm();
            if (alarm == null) {
                return false;
            }
            var rally = alarm.rally();
            if (VillageDefense.isDefenseRole(role())) {
                destination = level.getBlockState(rally).isAir() ? rally : rally.above();
            } else {
                destination = HearthServices.buildingsOrStub().getHome(profile.getVillagerId())
                        .map(home -> new BlockPos((home.minCorner().getX() + home.maxCorner().getX()) / 2,
                                home.minCorner().getY(), (home.minCorner().getZ() + home.maxCorner().getZ()) / 2))
                        .orElse(rally.above());
            }
            return level.hasChunkAt(destination);
        }

        @Override public boolean canContinueToUse() {
            return available() && alarm() != null;
        }

        @Override public void start() {
            navigate(destination, 0.65);
        }

        @Override public void tick() {
            if (mob.distanceToSqr(destination.getCenter()) > 4 && mob.getNavigation().isDone()) {
                navigate(destination, 0.65);
            }
        }
    }

    private static final class Patrol extends DefenseGoal {
        private int index;
        private List<BlockPos> points = List.of();

        Patrol(ServerLevel level, PathfinderMob mob, IVillagerProfile profile) {
            super(level, mob, profile);
        }

        @Override public boolean canUse() {
            var assignment = assignment();
            if (!available() || !onShift() || assignment == null || assignment.patrol().isEmpty()) {
                return false;
            }
            points = assignment.patrol();
            index %= points.size();
            return true;
        }

        @Override public boolean canContinueToUse() {
            var assignment = assignment();
            return available() && onShift() && assignment != null && assignment.patrol().equals(points);
        }

        private boolean onShift() {
            return mob instanceof TownVillager citizen && citizen.getActivity() == Activity.WORK;
        }

        @Override public void start() {
            visitNext();
        }

        @Override public void tick() {
            if (mob.getNavigation().isDone() && mob.tickCount % 20 == 0) {
                visitNext();
            }
        }

        private void visitNext() {
            var next = points.get(index);
            index = (index + 1) % points.size();
            if (level.hasChunkAt(next)) {
                navigate(next, 0.58);
            }
        }
    }
}
