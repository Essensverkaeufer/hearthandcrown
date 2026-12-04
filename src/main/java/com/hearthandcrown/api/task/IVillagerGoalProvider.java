package com.hearthandcrown.api.task;

import com.hearthandcrown.api.IVillagerProfile;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.GoalSelector;

/**
 * Lets modules other than {@code ai/} add behavior to TownVillagers without editing them,
 * e.g. GPT's guard combat goals or a fire-fighting goal.
 * Register with {@link com.hearthandcrown.api.HearthServices#registerGoalProvider}.
 * <p>
 * The villager calls {@link #addGoals} when it is created or loaded, and again whenever its
 * profession or tier changes. Before each call the villager removes every goal providers
 * added last time, so a provider only adds what fits the current profile and never needs to
 * remove anything itself.
 * <p>
 * Priorities: TownVillager's own schedule goals use 3-9. Use 0-2 for things that must
 * interrupt the schedule (combat, fleeing, fire), 10+ for idle filler.
 */
public interface IVillagerGoalProvider {

    void addGoals(PathfinderMob villager, GoalSelector goals, GoalSelector targets, IVillagerProfile profile);
}
