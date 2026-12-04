package com.hearthandcrown.client.ui;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Client-side view model holding the active village summary for HUD & Ledger rendering.
 */
public final class ClientVillageSnapshot {
    private static UUID activeVillageId;
    private static String villageName = "Unclaimed Wilds";
    private static int population = 0;
    private static int happinessPercent = 75;
    private static int treasuryEmeralds = 0;
    private static String activeAlert = "";

    private ClientVillageSnapshot() {
    }

    public static void update(UUID villageId, String name, int pop, int happiness, int treasury, String alert) {
        activeVillageId = villageId;
        villageName = name;
        population = pop;
        happinessPercent = happiness;
        treasuryEmeralds = treasury;
        activeAlert = alert == null ? "" : alert;
    }

    public static boolean isInVillage() {
        return activeVillageId != null;
    }

    public static UUID getActiveVillageId() {
        return activeVillageId;
    }

    public static String getVillageName() {
        return villageName;
    }

    public static int getPopulation() {
        if (activeVillageId != null) {
            List<IVillagerProfile> list = HearthServices.villagerRegistryOrStub().getVillagers(activeVillageId);
            if (!list.isEmpty()) {
                return list.size();
            }
        }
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

    public static List<IVillagerProfile> getRoster() {
        if (activeVillageId == null) {
            return Collections.emptyList();
        }
        return HearthServices.villagerRegistryOrStub().getVillagers(activeVillageId);
    }
}
