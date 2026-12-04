package com.hearthandcrown.ai.road;

import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.profile.TraitInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.List;

/**
 * Applies the villager's movement-speed modifiers: road bonus (re-checked as it walks)
 * and trait speed (Lazy, Workaholic).
 */
public final class VillagerSpeed {

    public static final ResourceLocation ROAD_SPEED = id("road_speed");
    public static final ResourceLocation TRAIT_SPEED = id("trait_speed");

    private VillagerSpeed() {
    }

    /** Call every few ticks; updates the road bonus for the block the villager stands on. */
    public static Roads updateRoadBonus(PathfinderMob mob) {
        Roads road = Roads.of(mob.level().getBlockState(mob.getBlockPosBelowThatAffectsMyMovement()));
        if (road == Roads.NONE) {
            road = Roads.of(mob.getBlockStateOn());
        }
        apply(mob, ROAD_SPEED, road.speedBonus());
        return road;
    }

    public static void updateTraitBonus(PathfinderMob mob, List<Trait> traits) {
        double multiplier = 1.0;
        for (Trait t : traits) {
            multiplier *= TraitInfo.speedMultiplier(t);
        }
        apply(mob, TRAIT_SPEED, multiplier - 1.0);
    }

    private static void apply(PathfinderMob mob, ResourceLocation id, double amount) {
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        AttributeModifier current = speed.getModifier(id);
        if (amount == 0.0) {
            if (current != null) speed.removeModifier(id);
        } else if (current == null || current.amount() != amount) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, path);
    }
}
