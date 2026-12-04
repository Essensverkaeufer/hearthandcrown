package com.hearthandcrown.villager;

import com.hearthandcrown.api.HearthMilestones;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.event.TradeCaravanArrivedEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.UUID;

/** Awards Hearth & Crown advancements from villager/ai/worldsim events (#117). */
public final class VillageMilestones {

    private VillageMilestones() {
    }

    /** Awards {@code id} to every online member of the village. */
    public static void awardMembers(ServerLevel level, UUID village, String id) {
        if (village == null) return;
        HearthServices.villagesOrStub().getVillage(level, village).ifPresent(v -> {
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                if (v.memberPlayerIds().contains(player.getUUID())) HearthMilestones.award(player, id);
            }
        });
    }

    /** Awards {@code id} to one player if they are online. */
    public static void awardPlayer(UUID player, String id) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerPlayer sp = server.getPlayerList().getPlayer(player);
        if (sp != null) HearthMilestones.award(sp, id);
    }

    static void onCaravan(TradeCaravanArrivedEvent event) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) awardMembers(server.overworld(), event.getVillageId(), "trade_caravan_arrived");
    }
}
