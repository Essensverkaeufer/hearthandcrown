package com.hearthandcrown.client;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Tracks the currently selected villager, room, or patrol waypoint in RTS Command Mode.
 */
public final class RtsSelectionState {
    private static UUID selectedVillagerId;
    private static BlockPos selectedPos;
    private static BlockPos patrolWaypoint;

    private RtsSelectionState() {
    }

    public static void selectVillager(@Nullable UUID villagerId) {
        selectedVillagerId = villagerId;
    }

    @Nullable
    public static UUID getSelectedVillagerId() {
        return selectedVillagerId;
    }

    public static void selectPos(@Nullable BlockPos pos) {
        selectedPos = pos == null ? null : pos.immutable();
    }

    @Nullable
    public static BlockPos getSelectedPos() {
        return selectedPos;
    }

    public static void setPatrolWaypoint(@Nullable BlockPos pos) {
        patrolWaypoint = pos == null ? null : pos.immutable();
    }

    @Nullable
    public static BlockPos getPatrolWaypoint() {
        return patrolWaypoint;
    }

    public static boolean assignSelectedHome(UUID villageId) {
        if (selectedVillagerId == null) {
            return false;
        }
        return HearthServices.buildingsOrStub().claimBed(villageId, selectedVillagerId).isPresent();
    }

    public static boolean assignSelectedJob(UUID villageId, ProfessionType job) {
        if (selectedVillagerId == null) {
            return false;
        }
        return HearthServices.buildingsOrStub().claimWorkplace(villageId, selectedVillagerId, job).isPresent();
    }

    public static void clear() {
        selectedVillagerId = null;
        selectedPos = null;
        patrolWaypoint = null;
    }
}
