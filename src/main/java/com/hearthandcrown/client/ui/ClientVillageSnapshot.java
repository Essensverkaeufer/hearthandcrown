package com.hearthandcrown.client.ui;

import net.minecraft.world.item.ItemStack;

import com.hearthandcrown.api.model.ExpeditionSummary;
import com.hearthandcrown.api.model.TradeRouteSummary;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

/**
 * Client-side view model holding the active village summary, border geometry, and roster.
 */
public final class ClientVillageSnapshot {
    private static boolean inVillage = false;
    private static UUID activeVillageId;
    private static String villageName = "Unclaimed Wilds";
    private static BlockPos centerPos = BlockPos.ZERO;
    private static int radius = 128;
    private static int population = 0;
    private static int happinessPercent = 75;
    private static int treasuryEmeralds = 0;
    private static String activeAlert = "";
    private static List<VillageSnapshotPayload.VillagerSummary> roster = List.of();
    private static List<VillageSnapshotPayload.RoomSummary> rooms = List.of();
    private static VillageSnapshotPayload.EconomySummary economy = VillageSnapshotPayload.EconomySummary.EMPTY;
    private static List<String> tradeSummaries = List.of();
    private static List<VillageSnapshotPayload.ConstructionSiteSummary> constructionSites = List.of();
    private static List<VillageSnapshotPayload.HistoryPoint> history = List.of();
    private static List<TradeRouteSummary> tradeRoutes = List.of();
    private static List<ExpeditionSummary> expeditions = List.of();
    private static String season = "SPRING";

    private ClientVillageSnapshot() {
    }

    public static void apply(VillageSnapshotPayload payload) {
        banner = payload.banner() == null ? ItemStack.EMPTY : payload.banner();
        boolean wasInVillage = inVillage;
        String prevName = villageName;
        UUID prevId = activeVillageId;

        inVillage = payload.inVillage();
        activeVillageId = payload.inVillage() ? payload.villageId() : null;
        villageName = payload.villageName();
        centerPos = payload.centerPos();
        radius = payload.radius();
        population = payload.population();
        happinessPercent = payload.happinessPercent();
        treasuryEmeralds = payload.treasuryEmeralds();
        activeAlert = payload.activeAlert() == null ? "" : payload.activeAlert();
        roster = payload.roster() == null ? List.of() : payload.roster();
        rooms = payload.rooms() == null ? List.of() : payload.rooms();
        economy = payload.economy() == null ? VillageSnapshotPayload.EconomySummary.EMPTY : payload.economy();
        tradeSummaries = payload.tradeSummaries() == null ? List.of() : payload.tradeSummaries();
        constructionSites = payload.constructionSites() == null ? List.of() : payload.constructionSites();
        history = payload.history() == null ? List.of() : payload.history();
        tradeRoutes = payload.tradeRoutes() == null ? List.of() : payload.tradeRoutes();
        expeditions = payload.expeditions() == null ? List.of() : payload.expeditions();
        season = (payload.season() == null || payload.season().isBlank()) ? "SPRING" : payload.season();

        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null) {
            if (!wasInVillage && inVillage) {
                mc.gui.setOverlayMessage(
                        Component.translatable("message.hearthandcrown.border.entering", villageName), false);
            } else if (wasInVillage && !inVillage) {
                mc.gui.setOverlayMessage(
                        Component.translatable("message.hearthandcrown.border.leaving", prevName), false);
            } else if (wasInVillage && inVillage && prevId != null && !prevId.equals(activeVillageId)) {
                mc.gui.setOverlayMessage(
                        Component.translatable("message.hearthandcrown.border.entering", villageName), false);
            }
        }
    }

    public static void update(UUID villageId, String name, int pop, int happiness, int treasury, String alert) {
        inVillage = villageId != null;
        activeVillageId = villageId;
        villageName = name;
        population = pop;
        happinessPercent = happiness;
        treasuryEmeralds = treasury;
        activeAlert = alert == null ? "" : alert;
    }

    public static boolean isInVillage() {
        return inVillage && activeVillageId != null;
    }

    public static UUID getActiveVillageId() {
        return activeVillageId;
    }

    public static String getVillageName() {
        return villageName;
    }

    public static BlockPos getCenterPos() {
        return centerPos;
    }

    public static int getRadius() {
        return radius;
    }

    public static int getPopulation() {
        return population;
    }

    public static int getHappinessPercent() {
        return happinessPercent;
    }

    public static int getTreasuryEmeralds() {
        return treasuryEmeralds;
    }

    public static String getActiveAlert() {
        return activeAlert;
    }

    public static List<VillageSnapshotPayload.VillagerSummary> getRoster() {
        return roster;
    }

    public static List<VillageSnapshotPayload.RoomSummary> getRooms() {
        return rooms;
    }

    public static VillageSnapshotPayload.EconomySummary getEconomy() {
        return economy;
    }

    public static List<String> getTradeSummaries() {
        return tradeSummaries;
    }

    private static ItemStack banner = ItemStack.EMPTY;

    /** The village banner (#157), or empty. */
    public static ItemStack getBanner() {
        return banner;
    }

    public static List<VillageSnapshotPayload.ConstructionSiteSummary> getConstructionSites() {
        return constructionSites;
    }

    public static List<VillageSnapshotPayload.HistoryPoint> getHistory() {
        return history;
    }

    public static List<TradeRouteSummary> getTradeRoutes() {
        return tradeRoutes;
    }

    public static List<ExpeditionSummary> getExpeditions() {
        return expeditions;
    }

    public static String getSeason() {
        return season;
    }
}
