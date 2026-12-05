package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Optional;
import java.util.UUID;

/**
 * Market day (#240): every 7th in-game day villages with a valid market hold a gathering from 10:00 to
 * 14:00. Members are told in the morning, merchants carry double stock all day.
 */
@EventBusSubscriber(modid = "hearthandcrown")
public final class MarketDay {

    public static final int EVERY_DAYS = 7;
    /** 10:00 and 14:00 in day ticks (0 = 06:00). */
    public static final long START = 4_000;
    public static final long END = 8_000;

    private MarketDay() {
    }

    public static boolean isMarketDay(ServerLevel level) {
        long day = Math.floorDiv(level.getServer().overworld().getDayTime(), 24_000L);
        return Math.floorMod(day, EVERY_DAYS) == EVERY_DAYS - 1;
    }

    public static boolean isGatheringTime(ServerLevel level) {
        long t = Math.floorMod(level.getServer().overworld().getDayTime(), 24_000L);
        return isMarketDay(level) && t >= START && t < END;
    }

    /** The market sign of the village, if it has a valid market. */
    public static Optional<BlockPos> marketOf(UUID village) {
        return HearthServices.buildingsOrStub().getRooms(village, RoomType.MARKET).stream()
                .filter(r -> r.valid()).map(r -> r.signPos()).findFirst();
    }

    @SubscribeEvent
    public static void announce(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (Math.floorMod(level.getDayTime(), 24_000L) != 1_000 || !isMarketDay(level)) return;
        for (var village : VillageSavedData.get(level).allVillages()) {
            if (marketOf(village.villageId()).isEmpty()) continue;
            var msg = Component.translatable("message.hearthandcrown.market_day", village.name());
            level.players().stream().filter(p -> village.memberPlayerIds().contains(p.getUUID()))
                    .forEach(p -> p.displayClientMessage(msg, false));
        }
    }
}
