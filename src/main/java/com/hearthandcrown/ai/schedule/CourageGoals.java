package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.TraitInfo;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;

/**
 * Trait-dependent reaction to danger: most villagers panic and run; Brave and Hotheaded
 * villagers fight back against whatever hurt them.
 */
public final class CourageGoals {

    private CourageGoals() {
    }

    static boolean fightsBack(TownVillager villager) {
        return com.hearthandcrown.ai.orders.OrderGoals.isGuarding(villager)
                || villager.profile().map(p -> TraitInfo.fightsBack(p.getTraits())).orElse(false);
    }

    /** Panic, unless the villager is brave. */
    public static final class Flee extends PanicGoal {
        private final TownVillager villager;

        public Flee(TownVillager villager) {
            super(villager, 0.65);
            this.villager = villager;
        }

        @Override
        public boolean canUse() {
            return !fightsBack(villager) && super.canUse();
        }
    }

    /** Melee attack the current target, only for brave villagers. */
    public static final class FightBack extends MeleeAttackGoal {
        private final TownVillager villager;

        public FightBack(TownVillager villager) {
            super(villager, 0.7, false);
            this.villager = villager;
        }

        @Override
        public boolean canUse() {
            return fightsBack(villager) && super.canUse();
        }
    }

    /** Targets whoever hurt the villager, only for brave villagers. Never targets players. */
    public static final class Retaliate extends HurtByTargetGoal {
        private final TownVillager villager;

        public Retaliate(TownVillager villager) {
            super(villager);
            this.villager = villager;
        }

        @Override
        public boolean canUse() {
            return fightsBack(villager) && super.canUse()
                    && !(villager.getLastHurtByMob() instanceof net.minecraft.world.entity.player.Player);
        }
    }
}
