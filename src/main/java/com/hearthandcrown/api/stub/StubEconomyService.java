package com.hearthandcrown.api.stub;

import com.hearthandcrown.api.IEconomyService;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.NeedEvaluation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.UUID;

/**
 * Fallback stub for {@link IEconomyService} when the economy module is not registered.
 */
public class StubEconomyService implements IEconomyService {
    private static final NeedEvaluation NEUTRAL_EVALUATION =
            new NeedEvaluation(75.0f, false, Collections.emptyList());

    @Override
    public void requestHaulTask(UUID villageId, BlockPos from, BlockPos to, ItemStack stack) {
        // No-op in stub
    }

    @Override
    public NeedEvaluation evaluateVillagerNeeds(UUID villageId, IVillagerProfile villager) {
        return NEUTRAL_EVALUATION;
    }

    @Override
    public int collectTaxes(UUID villageId) {
        return 0;
    }
}
