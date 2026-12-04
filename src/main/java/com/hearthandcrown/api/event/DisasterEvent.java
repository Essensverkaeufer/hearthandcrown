package com.hearthandcrown.api.event;

import com.hearthandcrown.api.model.DisasterType;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.Event;

import java.util.UUID;

public class DisasterEvent extends Event {
    private final UUID villageId;
    private final DisasterType type;
    private final BlockPos epicenter;

    public DisasterEvent(UUID villageId, DisasterType type, BlockPos epicenter) {
        this.villageId = villageId;
        this.type = type;
        this.epicenter = epicenter;
    }

    public UUID getVillageId() {
        return villageId;
    }

    public DisasterType getType() {
        return type;
    }

    public BlockPos getEpicenter() {
        return epicenter;
    }
}
