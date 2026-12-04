package com.hearthandcrown.villager.client;

import com.hearthandcrown.villager.VillagerModule;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only registration for the villager module. Only loaded on the physical client. */
public final class VillagerClientSetup {

    private VillagerClientSetup() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(VillagerModule.TOWN_VILLAGER.get(), TownVillagerRenderer::new));
    }
}
