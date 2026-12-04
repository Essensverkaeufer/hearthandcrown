package com.hearthandcrown.api.task;

import com.hearthandcrown.api.model.ProfessionType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;
import java.util.UUID;

/**
 * A module that hands out {@link WorkTask}s to villagers (e.g. GPT's HaulTaskManager,
 * Antigravity's blueprint builder). Register any number of sources with
 * {@link com.hearthandcrown.api.HearthServices#registerWorkTaskSource}.
 * <p>
 * Contract:
 * <ul>
 *   <li>{@link #claimNext} gives a task to exactly one villager. The source must not hand
 *       the same task to anyone else until it is completed or abandoned.</li>
 *   <li>Every claimed task gets exactly one {@link #complete} call, including when the
 *       villager dies, unloads for good or goes away.</li>
 *   <li>A source may expire a claim that has had no result for a long time
 *       (suggested: 2 in-game hours) and hand it out again; a late {@link #complete}
 *       for an expired task must be ignored.</li>
 *   <li>All calls happen on the server thread.</li>
 * </ul>
 */
public interface IWorkTaskSource {

    /**
     * Claims the best task for this villager, if any.
     *
     * @param near the villager's current position, so sources can prefer nearby work
     */
    Optional<WorkTask> claimNext(ServerLevel level, UUID villageId, UUID villagerId, ProfessionType job, BlockPos near);

    /** Reports how a task this source handed out ended. */
    void complete(UUID taskId, UUID villagerId, TaskResult result);
}
