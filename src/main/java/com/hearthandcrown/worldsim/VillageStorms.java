package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.net.VillageNetwork;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashSet;
import java.util.UUID;

/** Sustained thunderstorms flood exposed village farms until the thunder ends. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class VillageStorms {
    static final long SEVERE_AFTER_TICKS = 600;
    static final String ALERT_KEY = "alert.hearthandcrown.severe_storm";
    private static final int SAMPLE_TICKS = 20;

    private VillageStorms() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % SAMPLE_TICKS == 0) {
            sample(level, now, HearthServices.config().disastersEnabled() && level.isThundering());
        }
    }

    static void sample(ServerLevel level, long now, boolean thunder) {
        var ledger = StormLedger.get(level);
        if (!thunder) {
            if (ledger.thunderSince >= 0 || !ledger.flooded.isEmpty()) {
                ledger.thunderSince = -1;
                ledger.flooded.forEach(village -> clearAlert(village, now));
                ledger.flooded.clear();
                ledger.setDirty();
            }
            return;
        }
        if (ledger.thunderSince < 0 || ledger.thunderSince > now) {
            ledger.thunderSince = now;
            ledger.setDirty();
        }
        if (now - ledger.thunderSince < SEVERE_AFTER_TICKS) {
            return;
        }
        var seen = new HashSet<UUID>();
        for (var village : VillageSavedData.get(level).allVillages()) {
            UUID id = village.villageId();
            seen.add(id);
            if (!level.hasChunkAt(village.centerPos())) {
                continue;
            }
            if (hasExposedFarm(level, id)) {
                if (ledger.flooded.add(id)) {
                    ledger.setDirty();
                    notifyMembers(level, village);
                    DisasterInsurance.fund(level, village, InsuranceLedger.Cause.FLOOD, ledger.thunderSince);
                }
                if (VillageNetwork.getActiveAlert(id, now).isEmpty()) {
                    VillageNetwork.setAlert(id, alert(), now);
                }
            } else if (ledger.flooded.remove(id)) {
                ledger.setDirty();
                clearAlert(id, now);
            }
        }
        if (ledger.flooded.removeIf(id -> !seen.contains(id))) {
            ledger.setDirty();
        }
    }

    private static void notifyMembers(ServerLevel level, VillageData village) {
        for (var player : level.players()) {
            if (village.memberPlayerIds().contains(player.getUUID())) {
                player.displayClientMessage(Component.translatable(ALERT_KEY), false);
            }
        }
    }

    private static String alert() {
        return Component.translatableWithFallback(ALERT_KEY, "Severe storm: exposed farms are flooded.").getString();
    }

    private static void clearAlert(UUID village, long now) {
        if (VillageNetwork.getActiveAlert(village, now).equals(alert())) {
            VillageNetwork.setAlert(village, "", now);
        }
    }

    private static boolean hasExposedFarm(ServerLevel level, UUID village) {
        return HearthServices.buildingsOrStub().getRooms(village, RoomType.FARM).stream()
                .anyMatch(room -> room.valid() && exposed(level, room.signPos()));
    }

    private static boolean exposed(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.isRainingAt(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos));
    }

    @SubscribeEvent
    public static void beforeCropGrowth(CropGrowEvent.Pre event) {
        if (event.getResult() == CropGrowEvent.Pre.Result.DEFAULT && event.getState().getBlock() instanceof CropBlock
                && event.getLevel() instanceof ServerLevel level && level.dimension() == ServerLevel.OVERWORLD
                && level.isThundering() && HearthServices.config().disastersEnabled()
                && level.random.nextBoolean() && slowsFarmGrowth(level, event.getPos())) {
            event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        }
    }

    static boolean slowsFarmGrowth(ServerLevel level, BlockPos crop) {
        var ledger = StormLedger.get(level);
        if (ledger.flooded.isEmpty() || !level.isRainingAt(crop.above())) {
            return false;
        }
        var insurance = InsuranceLedger.get(level);
        for (UUID id : ledger.flooded) {
            if (DisasterInsurance.floodCovered(insurance, id, ledger.thunderSince)) {
                continue;
            }
            for (var farm : HearthServices.buildingsOrStub().getRooms(id, RoomType.FARM)) {
                var min = farm.minCorner();
                var max = farm.maxCorner();
                if (farm.valid() && crop.getX() >= min.getX() && crop.getX() <= max.getX()
                        && crop.getY() >= min.getY() && crop.getY() <= max.getY() + 1
                        && crop.getZ() >= min.getZ() && crop.getZ() <= max.getZ()) {
                    return true;
                }
            }
        }
        return false;
    }
}
