package com.hearthandcrown.client;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks the currently selected villager(s), room, or patrol waypoint in RTS Command Mode.
 */
public final class RtsSelectionState {
    private static final Set<UUID> SELECTED_VILLAGER_IDS = new LinkedHashSet<>();
    private static BlockPos selectedPos;
    private static BlockPos patrolWaypoint;

    private RtsSelectionState() {
    }

    public static void selectVillager(@Nullable UUID villagerId) {
        SELECTED_VILLAGER_IDS.clear();
        if (villagerId != null) {
            SELECTED_VILLAGER_IDS.add(villagerId);
        }
    }

    public static void toggleVillager(@Nullable UUID villagerId) {
        if (villagerId == null) {
            return;
        }
        if (!SELECTED_VILLAGER_IDS.remove(villagerId)) {
            SELECTED_VILLAGER_IDS.add(villagerId);
        }
    }

    public static void selectVillagers(Collection<UUID> ids) {
        SELECTED_VILLAGER_IDS.clear();
        if (ids != null) {
            SELECTED_VILLAGER_IDS.addAll(ids);
        }
    }

    public static boolean isSelected(@Nullable UUID villagerId) {
        return villagerId != null && SELECTED_VILLAGER_IDS.contains(villagerId);
    }

    public static Set<UUID> getSelectedVillagerIds() {
        return Collections.unmodifiableSet(SELECTED_VILLAGER_IDS);
    }

    public static int getSelectedCount() {
        return SELECTED_VILLAGER_IDS.size();
    }

    @Nullable
    public static UUID getSelectedVillagerId() {
        return SELECTED_VILLAGER_IDS.isEmpty() ? null : SELECTED_VILLAGER_IDS.iterator().next();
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
        UUID primary = getSelectedVillagerId();
        if (primary == null) {
            return false;
        }
        return HearthServices.buildingsOrStub().claimBed(villageId, primary).isPresent();
    }

    public static boolean assignSelectedJob(UUID villageId, ProfessionType job) {
        UUID primary = getSelectedVillagerId();
        if (primary == null) {
            return false;
        }
        return HearthServices.buildingsOrStub().claimWorkplace(villageId, primary, job).isPresent();
    }

    public static void clear() {
        SELECTED_VILLAGER_IDS.clear();
        selectedPos = null;
        patrolWaypoint = null;
    }
}
