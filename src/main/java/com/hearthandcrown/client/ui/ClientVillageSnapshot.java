package com.hearthandcrown.client.ui;

import com.hearthandcrown.core.net.VillageSnapshotPayload;

import java.util.List;
import java.util.UUID;

/**
 * Client-side view model holding the active village summary and roster for HUD & Ledger rendering.
 */
public final class ClientVillageSnapshot {
    private static boolean inVillage = false;
    private static UUID activeVillageId;
    private static String villageName = "Unclaimed Wilds";
    private static int population = 0;
    private static int happinessPercent = 75;
    private static int treasuryEmeralds = 0;
    private static String activeAlert = "";
    private static List<VillageSnapshotPayload.VillagerSummary> roster = List.of();

    private ClientVillageSnapshot() {
    }

    public static void apply(VillageSnapshotPayload payload) {
        inVillage = payload.inVillage();
        activeVillageId = payload.inVillage() ? payload.villageId() : null;
        villageName = payload.villageName();
        population = payload.population();
        happinessPercent = payload.happinessPercent();
        treasuryEmeralds = payload.treasuryEmeralds();
        activeAlert = payload.activeAlert() == null ? "" : payload.activeAlert();
        roster = payload.roster() == null ? List.of() : payload.roster();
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
}
