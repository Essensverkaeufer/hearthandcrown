package com.hearthandcrown.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;

import java.util.UUID;

/**
 * Fired by {@code core/} immediately after a new village is persisted in {@code VillageSavedData}.
 */
public class VillageFoundedEvent extends Event {
    private final UUID villageId;
    private final ServerLevel level;
    private final BlockPos center;
    private final Player founder;

    public VillageFoundedEvent(UUID villageId, ServerLevel level, BlockPos center, Player founder) {
        this.villageId = villageId;
        this.level = level;
        this.center = center.immutable();
        this.founder = founder;
    }

    public UUID getVillageId() {
        return villageId;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public BlockPos getCenter() {
        return center;
    }

    public Player getFounder() {
        return founder;
    }
}
