package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.production.WorkshopCrafting;
import com.hearthandcrown.production.WorkshopRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.Comparator;
import java.util.List;

/**
 * The single place where {@code ai/} calls GPT's {@code production/} module: one "work at station"
 * step. Kept in one class so a future api contract can replace it without touching the goals.
 */
final class ProductionBridge {

    enum Outcome { CRAFTED, WORKING, IDLE }

    private ProductionBridge() {
    }

    /**
     * Works {@code workedTicks} at the station: tries the station's recipes in id order and crafts the
     * first one whose inputs are present once enough work has been put in.
     */
    static Outcome work(ServerLevel level, RoomInstance station, IVillagerProfile worker, int workedTicks) {
        List<ResourceLocation> recipes = WorkshopRecipes.atStation(level.getServer(), station.type()).keySet().stream()
                .sorted(Comparator.comparing(ResourceLocation::toString))
                .toList();
        boolean working = false;
        for (ResourceLocation id : recipes) {
            WorkshopCrafting.Result r = WorkshopCrafting.craftBatch(level, station.villageId(), station, worker, id, workedTicks);
            switch (r) {
                case CRAFTED -> {
                    return Outcome.CRAFTED;
                }
                case STILL_WORKING -> working = true;
                default -> {
                }
            }
        }
        return working ? Outcome.WORKING : Outcome.IDLE;
    }
}
