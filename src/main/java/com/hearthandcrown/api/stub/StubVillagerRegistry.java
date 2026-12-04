package com.hearthandcrown.api.stub;

import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.IVillagerRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** No-op registry used until the real {@code villager/} implementation is registered. */
public final class StubVillagerRegistry implements IVillagerRegistry {

    @Override
    public List<IVillagerProfile> getVillagers(UUID villageId) {
        return List.of();
    }

    @Override
    public Optional<IVillagerProfile> getProfile(UUID villagerId) {
        return Optional.empty();
    }

    @Override
    public Optional<Entity> findLoadedEntity(ServerLevel level, UUID villagerId) {
        return Optional.empty();
    }

    @Override
    public void setHappinessModifier(UUID villagerId, ResourceLocation source, float delta, long durationTicks) {
    }

    @Override
    public void clearHappinessModifier(UUID villagerId, ResourceLocation source) {
    }

    @Override
    public void setAway(UUID villagerId, boolean away) {
    }

    @Override
    public boolean isAway(UUID villagerId) {
        return false;
    }
}
