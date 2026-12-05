package com.hearthandcrown.compat.jade;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.block.TownHallLecternBlock;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.worldsim.VillageSeasons;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Jade-independent helper for building server-synced Town Hall Lectern NBT data and tooltip lines (#303).
 */
public final class JadeLecternData {

    private static final int LECTERN_VILLAGE_RANGE = 192;

    private JadeLecternData() {
    }

    public static void appendServerData(CompoundTag data, ServerLevel serverLevel, BlockPos pos, Block block) {
        if (!(block instanceof TownHallLecternBlock)) {
            return;
        }
        VillageSavedData savedData = VillageSavedData.get(serverLevel);
        Optional<VillageData> villageOpt = savedData.findNearest(pos, LECTERN_VILLAGE_RANGE);
        if (villageOpt.isEmpty()) {
            data.putBoolean("LecternUnfounded", true);
            return;
        }

        VillageData village = villageOpt.get();
        int population = HearthServices.villagerRegistryOrStub()
                .getVillagersInVillage(village.villageId()).size();
        String seasonKey = VillageSeasons.current(serverLevel).name().toLowerCase(Locale.ROOT);

        data.putString("LecternVillageName", village.name());
        data.putInt("LecternPopulation", population);
        data.putInt("LecternTreasury", village.treasuryEmeralds());
        data.putInt("LecternPrestige", village.prestige());
        data.putString("LecternSeason", seasonKey);
        data.putBoolean("LecternVisitorAccess", savedData.isVisitorAccessAllowed(village.villageId()));
    }

    public static List<Component> buildTooltipLines(CompoundTag data) {
        if (data.getBoolean("LecternUnfounded")) {
            return List.of(Component.translatable("jade.hearthandcrown.lectern.unfounded")
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (!data.contains("LecternVillageName")) {
            return List.of();
        }

        List<Component> lines = new ArrayList<>();
        String villageName = data.getString("LecternVillageName");
        String seasonKey = data.getString("LecternSeason");
        Component seasonComponent = Component.translatable("jade.hearthandcrown.season." + seasonKey);
        lines.add(Component.translatable("jade.hearthandcrown.lectern.header", villageName, seasonComponent)
                .withStyle(ChatFormatting.GOLD));

        lines.add(Component.translatable("jade.hearthandcrown.lectern.stats",
                        data.getInt("LecternPopulation"),
                        data.getInt("LecternTreasury"),
                        data.getInt("LecternPrestige"))
                .withStyle(ChatFormatting.WHITE));

        boolean visitors = data.getBoolean("LecternVisitorAccess");
        lines.add(Component.translatable(visitors
                        ? "jade.hearthandcrown.lectern.visitors_open"
                        : "jade.hearthandcrown.lectern.visitors_closed")
                .withStyle(visitors ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        return lines;
    }
}
