package com.hearthandcrown.building;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.task.IWorkTaskSource;
import com.hearthandcrown.api.task.TaskKind;
import com.hearthandcrown.api.task.TaskResult;
import com.hearthandcrown.api.task.WorkTask;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Publishes {@link TaskKind#BUILD_FETCH} and {@link TaskKind#BUILD_PLACE} tasks for Builder villagers
 * from active blueprint construction sites.
 */
public class BlueprintWorkTaskSource implements IWorkTaskSource {
    private static final long CLAIM_TIMEOUT_TICKS = 2000L;

    private record PendingBuildStep(
            UUID villageId,
            BlueprintStructureLoader.BlockPlacement placement,
            boolean fetched
    ) {
    }

    private record ClaimedTask(
            PendingBuildStep step,
            long expiresAtTick
    ) {
    }

    private final Map<UUID, Queue<PendingBuildStep>> queuesByVillage = new ConcurrentHashMap<>();
    private final Map<UUID, ClaimedTask> claimedTasks = new ConcurrentHashMap<>();

    public void enqueueSite(ServerLevel level, UUID villageId, BlueprintManager.BlueprintDefinition def, BlockPos origin) {
        enqueueSite(level, villageId, def, origin, 0);
    }

    public void enqueueSite(ServerLevel level, UUID villageId, BlueprintManager.BlueprintDefinition def,
                            BlockPos origin, int rotationSteps) {
        Queue<PendingBuildStep> queue = queuesByVillage.computeIfAbsent(villageId, k -> new ArrayDeque<>());
        for (BlueprintStructureLoader.BlockPlacement placement :
                BlueprintStructureLoader.resolvePlacements(level, def, origin, rotationSteps)) {
            if (!level.getBlockState(placement.worldPos()).equals(placement.state())) {
                queue.add(new PendingBuildStep(villageId, placement, false));
            }
        }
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
        claimedTasks.put(taskId, new ClaimedTask(step, level.getGameTime() + CLAIM_TIMEOUT_TICKS));

        ItemStack neededItem = new ItemStack(step.placement().state().getBlock().asItem());
        Optional<BlockPos> warehouse = HearthServices.buildingsOrStub().findNearestWarehouse(villageId, step.placement().worldPos());

        if (!step.fetched() && warehouse.isPresent() && !neededItem.isEmpty()) {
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
            if (!step.fetched()) {
                queuesByVillage
                        .computeIfAbsent(step.villageId(), k -> new ArrayDeque<>())
                        .add(new PendingBuildStep(step.villageId(), step.placement(), true));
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
