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

    /**
     * Offers a merchant villager has for {@code player} today: the village's market trades with the
     * merchant's remaining daily stock and the player's bond discount applied. Empty if the village
     * has no valid market. A fresh object per call; pass its offers back to {@link #onMarketTrade}.
     * Owned by economy/ (#105).
     */
    default net.minecraft.world.item.trading.MerchantOffers getMarketOffers(
            net.minecraft.server.level.ServerLevel level, UUID villageId, UUID merchantVillager,
            net.minecraft.world.entity.player.Player player) {
        return new net.minecraft.world.item.trading.MerchantOffers();
    }

    /** Call after each completed trade with an offer from {@link #getMarketOffers}: uses stock, pays the treasury. */
    default void onMarketTrade(net.minecraft.server.level.ServerLevel level, UUID villageId, UUID merchantVillager,
                               net.minecraft.world.entity.player.Player player,
                               net.minecraft.world.item.trading.MerchantOffer offer) {
    }

    /** Economy overview for the Town Ledger (#104). Never null; {@link com.hearthandcrown.api.model.VillageEconomy#EMPTY} in stubs. */
    default com.hearthandcrown.api.model.VillageEconomy getVillageEconomy(net.minecraft.server.level.ServerLevel level,
                                                                         UUID villageId) {
        return com.hearthandcrown.api.model.VillageEconomy.EMPTY;
    }
}
