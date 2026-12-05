package com.hearthandcrown.building;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.task.IWorkTaskSource;
import com.hearthandcrown.api.task.TaskKind;
import com.hearthandcrown.api.task.TaskResult;
import com.hearthandcrown.api.task.WorkTask;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Publishes {@link TaskKind#BUILD_FETCH} and {@link TaskKind#BUILD_PLACE} tasks for Builder villagers
 * from active blueprint construction sites.
 */
public class BlueprintWorkTaskSource implements IWorkTaskSource {
    private static final long CLAIM_TIMEOUT_TICKS = 2000L;

    public record SiteProgress(
            UUID siteId,
            String displayName,
            BlockPos origin,
            int percent,
            String missingSummary
    ) {
    }

    private record ActiveSite(
            UUID siteId,
            UUID villageId,
            String displayName,
            BlockPos origin,
            List<BlueprintStructureLoader.BlockPlacement> placements
    ) {
    }

    private record PendingBuildStep(
            UUID siteId,
            UUID villageId,
            BlueprintStructureLoader.BlockPlacement placement,
            boolean fetched
    ) {
    }

    private record ClaimedTask(
            PendingBuildStep step,
            boolean isPlaceTask,
            long expiresAtTick
    ) {
    }

    private final Map<UUID, Queue<PendingBuildStep>> queuesByVillage = new ConcurrentHashMap<>();
    private final Map<UUID, List<ActiveSite>> sitesByVillage = new ConcurrentHashMap<>();
    private final Map<UUID, ClaimedTask> claimedTasks = new ConcurrentHashMap<>();

    public void enqueueSite(ServerLevel level, UUID villageId, BlueprintManager.BlueprintDefinition def, BlockPos origin) {
        enqueueSite(level, villageId, def, origin, 0);
    }

    public UUID enqueueSite(ServerLevel level, UUID villageId, BlueprintManager.BlueprintDefinition def,
                            BlockPos origin, int rotationSteps) {
        UUID siteId = UUID.randomUUID();
        Queue<PendingBuildStep> queue = queuesByVillage.computeIfAbsent(villageId, k -> new ArrayDeque<>());
        List<BlueprintStructureLoader.BlockPlacement> allPlacements =
                BlueprintStructureLoader.resolvePlacements(level, def, origin, rotationSteps);
        for (BlueprintStructureLoader.BlockPlacement placement : allPlacements) {
            if (!level.getBlockState(placement.worldPos()).equals(placement.state())) {
                queue.add(new PendingBuildStep(siteId, villageId, placement, false));
            }
        }
        if (!allPlacements.isEmpty()) {
            sitesByVillage.computeIfAbsent(villageId, k -> new ArrayList<>())
                    .add(new ActiveSite(siteId, villageId, def.displayName(), origin.immutable(), List.copyOf(allPlacements)));
        }
        return siteId;
    }

    public List<SiteProgress> getActiveSites(ServerLevel level, UUID villageId) {
        List<ActiveSite> sites = sitesByVillage.get(villageId);
        if (sites == null || sites.isEmpty()) {
            return List.of();
        }
        List<SiteProgress> result = new ArrayList<>();
        sites.removeIf(site -> {
            int total = site.placements().size();
            int placed = 0;
            Map<Item, Integer> missing = new LinkedHashMap<>();
            for (var p : site.placements()) {
                if (level.getBlockState(p.worldPos()).equals(p.state())) {
                    placed++;
                } else {
                    Item item = p.state().getBlock().asItem();
                    if (item != net.minecraft.world.item.Items.AIR) {
                        missing.merge(item, 1, Integer::sum);
                    }
                }
            }
            if (placed >= total) {
                onSiteComplete(level, site);
                return true;
            }
            int pct = total <= 0 ? 100 : Math.round((100.0f * placed) / total);
            String missingStr = missing.entrySet().stream()
                    .sorted(Map.Entry.<Item, Integer>comparingByValue().reversed())
                    .limit(3)
                    .map(e -> e.getValue() + "x " + e.getKey().getDescription().getString())
                    .collect(Collectors.joining(", "));
            result.add(new SiteProgress(site.siteId(), site.displayName(), site.origin(), pct, missingStr));
            return false;
        });
        return result;
    }

    /** A finished site registers its room by validating the blueprint's room sign (#227). */
    private static void onSiteComplete(ServerLevel level, ActiveSite site) {
        for (var p : site.placements()) {
            if (p.state().getBlock() instanceof RoomSignBlock
                    && level.getBlockEntity(p.worldPos()) instanceof RoomSignBlockEntity sign) {
                sign.validateRoom(level, site.villageId());
            }
        }
    }

    /** Removes and registers every finished site of the village. Returns how many finished. */
    public int checkCompleted(ServerLevel level, UUID villageId) {
        List<ActiveSite> sites = sitesByVillage.get(villageId);
        if (sites == null) return 0;
        int before = sites.size();
        sites.removeIf(site -> {
            for (var p : site.placements()) {
                if (!level.getBlockState(p.worldPos()).equals(p.state())) return false;
            }
            onSiteComplete(level, site);
            return true;
        });
        return before - sites.size();
    }

    public boolean cancelSite(UUID villageId, UUID siteId) {
        List<ActiveSite> sites = sitesByVillage.get(villageId);
        if (sites == null || !sites.removeIf(s -> s.siteId().equals(siteId))) {
            return false;
        }
        Queue<PendingBuildStep> queue = queuesByVillage.get(villageId);
        if (queue != null) {
            queue.removeIf(step -> step.siteId().equals(siteId));
        }
        claimedTasks.entrySet().removeIf(e -> e.getValue().step().siteId().equals(siteId));
        return true;
    }

    @Override
    public Optional<WorkTask> claimNext(ServerLevel level, UUID villageId, UUID villagerId, ProfessionType job, BlockPos near) {
        if (job != ProfessionType.BUILDER) {
            return Optional.empty();
        }
        expireStaleClaims(level.getGameTime());

        Queue<PendingBuildStep> queue = queuesByVillage.get(villageId);
        if (queue == null || queue.isEmpty()) {
            return Optional.empty();
        }
        PendingBuildStep step = queue.poll();
        UUID taskId = UUID.randomUUID();
        ItemStack neededItem = new ItemStack(step.placement().state().getBlock().asItem());
        Optional<BlockPos> warehouse = HearthServices.buildingsOrStub().findNearestWarehouse(villageId, step.placement().worldPos());
        boolean isFetch = !step.fetched() && warehouse.isPresent() && !neededItem.isEmpty();
        claimedTasks.put(taskId, new ClaimedTask(step, !isFetch, level.getGameTime() + CLAIM_TIMEOUT_TICKS));

        if (isFetch) {
            return Optional.of(new WorkTask(
                    taskId,
                    villageId,
                    TaskKind.BUILD_FETCH,
                    warehouse.get(),
                    step.placement().worldPos(),
                    neededItem,
                    step.placement().state(),
                    null,
                    50
            ));
        }

        return Optional.of(new WorkTask(
                taskId,
                villageId,
                TaskKind.BUILD_PLACE,
                null,
                step.placement().worldPos(),
                neededItem,
                step.placement().state(),
                null,
                50
        ));
    }

    @Override
    public void complete(UUID taskId, UUID villagerId, TaskResult result) {
        ClaimedTask claimed = claimedTasks.remove(taskId);
        if (claimed == null) {
            return;
        }
        PendingBuildStep step = claimed.step();
        if (result == TaskResult.SUCCESS) {
            if (claimed.isPlaceTask()) {
                var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
                if (server != null) checkCompleted(server.overworld(), step.villageId());
            } else {
                queuesByVillage
                        .computeIfAbsent(step.villageId(), k -> new ArrayDeque<>())
                        .add(new PendingBuildStep(step.siteId(), step.villageId(), step.placement(), true));
            }
        } else {
            queuesByVillage
                    .computeIfAbsent(step.villageId(), k -> new ArrayDeque<>())
                    .add(step);
        }
    }

    private void expireStaleClaims(long gameTime) {
        claimedTasks.entrySet().removeIf(entry -> {
            if (gameTime >= entry.getValue().expiresAtTick()) {
                PendingBuildStep step = entry.getValue().step();
                queuesByVillage.computeIfAbsent(step.villageId(), k -> new ArrayDeque<>()).add(step);
                return true;
            }
            return false;
        });
    }
}
