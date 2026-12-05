package com.hearthandcrown.worldsim;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.List;

final class RegionalTrade {
    private static final int LOCAL_DISTANCE = 384;
    private static final int DISTANCE_STEP = 512;
    private static final int MAX_DISTANCE = LOCAL_DISTANCE + 2 * DISTANCE_STEP;
    private static final long DAY = 24_000L;

    private RegionalTrade() {}

    static int distance(int partner) {
        return LOCAL_DISTANCE + Math.clamp(partner - 1, 0, 2) * DISTANCE_STEP;
    }

    private static int distanceTier(int blocks) {
        return (Math.clamp(blocks, LOCAL_DISTANCE, MAX_DISTANCE) - LOCAL_DISTANCE) / DISTANCE_STEP;
    }

    static long travelTicks(int blocks) {
        return 4_000L + distanceTier(blocks) * 2_000L;
    }

    static long restTicks(int blocks) {
        return DAY - 6_000 + distanceTier(blocks) * 6_000;
    }

    static ResourceLocation specialty(Collection<ResourceLocation> goods, long partnerSeed) {
        List<ResourceLocation> ordered = goods.stream().sorted().toList();
        return ordered.isEmpty() ? null : ordered.get(Math.floorMod(partnerSeed, ordered.size()));
    }

    static int quote(TradeGoods.Good good, int stock, int target, int reputation, int blocks,
                     boolean specialized, boolean importing) {
        int exportPrice = good.sell() + (stock < target / 2 ? 1 : 0) + reputation / 50;
        exportPrice += distanceTier(blocks) + (specialized ? 1 : 0);
        exportPrice = Math.min(63, exportPrice);
        if (!importing) {
            return exportPrice;
        }
        int importPrice = good.buy() + (stock < target / 2 ? 2 : 0) - reputation / 50;
        return Math.clamp(Math.max(exportPrice + 1, importPrice), 1, 64);
    }
}
