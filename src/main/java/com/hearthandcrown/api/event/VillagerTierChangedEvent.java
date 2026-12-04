package com.hearthandcrown.api.event;

import com.hearthandcrown.api.model.CitizenTier;
import net.neoforged.bus.api.Event;

import java.util.UUID;

public class VillagerTierChangedEvent extends Event {
    private final UUID villageId;
    private final UUID villagerId;
    private final CitizenTier oldTier;
    private final CitizenTier newTier;

    public VillagerTierChangedEvent(UUID villageId, UUID villagerId, CitizenTier oldTier, CitizenTier newTier) {
        this.villageId = villageId;
        this.villagerId = villagerId;
        this.oldTier = oldTier;
        this.newTier = newTier;
    }

    public UUID getVillageId() {
        return villageId;
    }

    public UUID getVillagerId() {
        return villagerId;
    }

    public CitizenTier getOldTier() {
        return oldTier;
    }

    public CitizenTier getNewTier() {
        return newTier;
    }
}
