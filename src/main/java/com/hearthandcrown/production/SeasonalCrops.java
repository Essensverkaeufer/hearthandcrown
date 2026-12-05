package com.hearthandcrown.production;

import com.hearthandcrown.worldsim.VillageSeasons;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

@EventBusSubscriber(modid = "hearthandcrown")
public final class SeasonalCrops {
    private SeasonalCrops() {}

    @SubscribeEvent
    public static void beforeGrowth(CropGrowEvent.Pre event) {
        if (event.getResult() == CropGrowEvent.Pre.Result.DEFAULT && event.getState().getBlock() instanceof CropBlock
                && event.getLevel() instanceof ServerLevel level && level.dimension() == ServerLevel.OVERWORLD
                && !VillageSeasons.usesExternalCalendar()
                && suppresses(VillageSeasons.current(level), level.random.nextDouble())) {
            event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        }
    }

    @SubscribeEvent
    public static void afterGrowth(CropGrowEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == ServerLevel.OVERWORLD
                && !VillageSeasons.usesExternalCalendar()) {
            var state = level.getBlockState(event.getPos());
            if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)
                    && grantsBonus(VillageSeasons.current(level), level.random.nextDouble())) {
                level.setBlock(event.getPos(), crop.getStateForAge(crop.getAge(state) + 1), 2);
            }
        }
    }

    static boolean suppresses(VillageSeasons.Season season, double roll) {
        return roll >= season.cropRate();
    }

    static boolean grantsBonus(VillageSeasons.Season season, double roll) {
        return roll < season.cropRate() - 1;
    }
}
