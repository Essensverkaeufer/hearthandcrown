package com.hearthandcrown.api.event;

import net.neoforged.bus.api.Event;

import java.util.UUID;

/** Posted by {@code worldsim/} when a village raid is over (#207). */
public class RaidEndedEvent extends Event {
    private final UUID villageId;
    private final int raiders;
    private final boolean repelled;

    public RaidEndedEvent(UUID villageId, int raiders, boolean repelled) {
        this.villageId = villageId;
        this.raiders = raiders;
        this.repelled = repelled;
    }

    public UUID getVillageId() {
        return villageId;
    }

    /** How many raiders the raid had. */
    public int getRaiders() {
        return raiders;
    }

    /** True if every raider was defeated; false if the raid timed out. */
    public boolean isRepelled() {
        return repelled;
    }
}
