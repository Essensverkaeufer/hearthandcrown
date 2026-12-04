package com.hearthandcrown.api.event;

import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.Event;

import java.util.UUID;

public class RaidTriggeredEvent extends Event {
    private final UUID villageId;
    private final int raidStrength;
    private final BlockPos spawnOrigin;

    public RaidTriggeredEvent(UUID villageId, int raidStrength, BlockPos spawnOrigin) {
        this.villageId = villageId;
        this.raidStrength = raidStrength;
        this.spawnOrigin = spawnOrigin;
    }

    public UUID getVillageId() {
        return villageId;
    }

    public int getRaidStrength() {
        return raidStrength;
    }

    public BlockPos getSpawnOrigin() {
        return spawnOrigin;
    }
}
