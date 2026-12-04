package com.hearthandcrown.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Lookup and mood hooks for all TownVillagers (implemented by Claude's {@code villager/} module).
 * <p>
 * Other modules read villagers and push mood effects through this interface instead of
 * touching {@code villager/} classes directly.
 */
public interface IVillagerRegistry {

    /** All villagers belonging to a village, loaded or not. */
    List<IVillagerProfile> getVillagers(UUID villageId);

    Optional<IVillagerProfile> getProfile(UUID villagerId);

    /** The villager's entity if its chunk is loaded in {@code level}. */
    Optional<Entity> findLoadedEntity(ServerLevel level, UUID villagerId);

    /**
     * Adds or replaces a timed happiness modifier.
     *
     * @param source        namespaced id of the cause, e.g. {@code hearthandcrown:unmet_food}.
     *                      Setting the same source again replaces the old value.
     * @param delta         change in happiness points (happiness is clamped to 0-100)
     * @param durationTicks how long it lasts; {@code <= 0} means until cleared
     */
    void setHappinessModifier(UUID villagerId, ResourceLocation source, float delta, long durationTicks);

    void clearHappinessModifier(UUID villagerId, ResourceLocation source);

    /**
     * Marks a villager as away from the village (e.g. on an expedition). Away villagers
     * are skipped by schedules, task claims and need evaluation until marked back.
     */
    void setAway(UUID villagerId, boolean away);

    boolean isAway(UUID villagerId);

    /**
     * Bond between a villager and a player, from -50 (wary) to 100 (devoted); 0 if they never met.
     * Markets may use it for discounts (30+ friend, 60+ close friend). Owned by villager/ (#23).
     */
    default int getPlayerBond(UUID villagerId, UUID playerId) {
        return 0;
    }

    /**
     * Creates a new villager bound to {@code villageId} and spawns it on free ground near
     * {@code near}: recruits, immigrants, rescued travellers. {@code job} may be null (unemployed).
     * Returns the new villager's UUID, or empty if it could not be spawned (or in stubs).
     * Owned by villager/ (#109).
     */
    default Optional<UUID> spawnVillager(ServerLevel level, UUID villageId, BlockPos near,
                                         @org.jetbrains.annotations.Nullable com.hearthandcrown.api.model.ProfessionType job) {
        return Optional.empty();
    }
}
