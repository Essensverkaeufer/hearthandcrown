package com.hearthandcrown.api.stub;

import com.hearthandcrown.api.IWorldSimService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** No illness, no fires: used when worldsim/ is not registered. */
public class StubWorldSimService implements IWorldSimService {
    @Override
    public boolean isSick(UUID villager) {
        return false;
    }

    @Override
    public boolean cure(ServerLevel level, UUID villager) {
        return false;
    }

    @Override
    public boolean isFireNear(ServerLevel level, BlockPos pos, int radius) {
        return false;
    }
}
