package com.hearthandcrown.api.event;

import com.hearthandcrown.api.model.RoomInstance;
import net.neoforged.bus.api.Event;

import java.util.UUID;

public class RoomValidatedEvent extends Event {
    private final UUID villageId;
    private final RoomInstance room;
    private final boolean valid;

    public RoomValidatedEvent(UUID villageId, RoomInstance room, boolean valid) {
        this.villageId = villageId;
        this.room = room;
        this.valid = valid;
    }

    public UUID getVillageId() {
        return villageId;
    }

    public RoomInstance getRoom() {
        return room;
    }

    public boolean isValid() {
        return valid;
    }
}
