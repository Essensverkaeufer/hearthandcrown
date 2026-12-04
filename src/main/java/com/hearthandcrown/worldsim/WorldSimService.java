package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IWorldSimService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.UUID;

/** {@link IWorldSimService} backed by the disaster ledger (#99). */
@EventBusSubscriber(modid = "hearthandcrown", bus = EventBusSubscriber.Bus.MOD)
public final class WorldSimService implements IWorldSimService {

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        HearthServices.registerWorldSim(new WorldSimService());
    }

    @Override
    public boolean isSick(UUID villager) {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server != null && DisasterLedger.get(server.overworld()).sick.containsKey(villager);
    }

    @Override
    public boolean cure(ServerLevel level, UUID villager) {
        return VillageDisasters.cure(level, villager);
    }

    @Override
    public boolean isFireNear(ServerLevel level, BlockPos pos, int radius) {
        long reach = (long) (radius + 24) * (radius + 24);
        for (BlockPos origin : DisasterLedger.get(level).fires.values()) {
            if (origin.distSqr(pos) > reach || !level.hasChunkAt(origin)) continue;
            for (BlockPos fire : VillageDisasters.firePositions(level, origin)) {
                if (fire.distSqr(pos) <= (long) radius * radius) return true;
            }
        }
        return false;
    }
}
