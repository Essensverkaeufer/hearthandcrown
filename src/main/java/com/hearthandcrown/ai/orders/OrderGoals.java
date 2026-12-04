package com.hearthandcrown.ai.orders;

import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.bond.PlayerOrder;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Standing orders from the dialogue screen (#23). Priority 2: they interrupt the daily schedule
 * (3-9) but not fleeing, fighting or village defense (0-1).
 */
public final class OrderGoals {

    public static final int PRIORITY = 2;

    private OrderGoals() {
    }

    static PlayerOrder orderOf(TownVillager villager) {
        return villager.profile().map(VillagerProfile::getOrder).orElse(PlayerOrder.NONE);
    }

    /** True while the villager holds a guard post (makes even timid villagers fight). */
    public static boolean isGuarding(TownVillager villager) {
        return orderOf(villager) == PlayerOrder.GUARD;
    }

    /** Walks with the player who gave the FOLLOW order and waits near them (holds MOVE so the schedule can't pull them away). */
    public static final class Follow extends Goal {
        private static final double START = 3.5 * 3.5;
        private static final double STOP = 2.0 * 2.0;
        private static final double LOST = 48 * 48;
        private final TownVillager villager;
        @Nullable
        private Player leader;
        private int repath;

        public Follow(TownVillager villager) {
            this.villager = villager;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Nullable
        private Player findLeader() {
            return villager.profile()
                    .filter(p -> p.getOrder() == PlayerOrder.FOLLOW && p.getOrderPlayer() != null)
                    .map(p -> villager.level().getPlayerByUUID(p.getOrderPlayer()))
                    .filter(pl -> pl.isAlive() && !pl.isSpectator() && villager.distanceToSqr(pl) < LOST)
                    .orElse(null);
        }

        @Override
        public boolean canUse() {
            leader = findLeader();
            return leader != null;
        }

        @Override
        public boolean canContinueToUse() {
            return leader != null && leader == findLeader();
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void tick() {
            villager.getLookControl().setLookAt(leader, 10f, villager.getMaxHeadXRot());
            double d = villager.distanceToSqr(leader);
            if (d < STOP) {
                villager.getNavigation().stop();
            } else if (d > START && --repath <= 0) {
                repath = 10;
                villager.getNavigation().moveTo(leader, d > 12 * 12 ? 0.75 : 0.6);
            }
        }

        @Override
        public void stop() {
            leader = null;
            villager.getNavigation().stop();
        }
    }

    /** Stays at the guard post; {@link GuardTarget} picks monsters for the melee goal. */
    public static final class Guard extends Goal {
        private final TownVillager villager;
        @Nullable
        private BlockPos post;

        public Guard(TownVillager villager) {
            this.villager = villager;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            post = villager.profile().filter(p -> p.getOrder() == PlayerOrder.GUARD).map(VillagerProfile::getGuardPos).orElse(null);
            return post != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            if (villager.getTarget() == null && villager.tickCount % 20 == 0
                    && villager.distanceToSqr(post.getCenter()) > 2.5 * 2.5) {
                villager.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.6);
            }
        }
    }

    /** While guarding, targets monsters within 12 blocks of the post. */
    public static final class GuardTarget extends NearestAttackableTargetGoal<Monster> {
        private final TownVillager villager;

        public GuardTarget(TownVillager villager) {
            super(villager, Monster.class, 10, true, false,
                    m -> villager.profile().map(VillagerProfile::getGuardPos)
                            .map(post -> m.distanceToSqr(post.getCenter()) < 12 * 12).orElse(false));
            this.villager = villager;
        }

        @Override
        public boolean canUse() {
            return isGuarding(villager) && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return isGuarding(villager) && super.canContinueToUse();
        }
    }

    /** Stands still and faces the player while the dialogue screen is open. */
    public static final class Talk extends Goal {
        private final TownVillager villager;
        @Nullable
        private Player partner;

        public Talk(TownVillager villager) {
            this.villager = villager;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            partner = villager.getTalkPartner();
            return partner != null;
        }

        @Override
        public boolean canContinueToUse() {
            return partner != null && partner == villager.getTalkPartner();
        }

        @Override
        public void start() {
            villager.getNavigation().stop();
        }

        @Override
        public void tick() {
            villager.getLookControl().setLookAt(partner, 30f, 30f);
        }

        @Override
        public void stop() {
            partner = null;
        }
    }
}
