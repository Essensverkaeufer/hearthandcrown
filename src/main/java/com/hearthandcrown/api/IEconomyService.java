package com.hearthandcrown.api;

import com.hearthandcrown.api.model.NeedEvaluation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Economy & logistics service contract (implemented by GPT's economy module).
 */
public interface IEconomyService {

    void requestHaulTask(UUID villageId, BlockPos from, BlockPos to, ItemStack stack);

    NeedEvaluation evaluateVillagerNeeds(UUID villageId, IVillagerProfile villager);

    int collectTaxes(UUID villageId);
}
