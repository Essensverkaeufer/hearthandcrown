package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.task.IWorkTaskSource;
import com.hearthandcrown.api.task.TaskKind;
import com.hearthandcrown.api.task.TaskResult;
import com.hearthandcrown.api.task.WorkTask;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.social.Mentoring;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Work shift: asks every {@link IWorkTaskSource} for a task, takes the highest-priority one
 * (the others are handed back as ABANDONED) and does it physically: walk, pick up, carry,
 * deliver or place. Every claimed task gets exactly one {@code complete} call.
 */
public class WorkTaskGoal extends ScheduledGoal {

    private static final int POLL_COOLDOWN = 100;
    private static final int TASK_TIMEOUT = 2400;
    private static final int XP_PER_TASK = 4;

    private enum Step { TO_PICKUP, TO_DROP }

    @Nullable
    private WorkTask task;
    @Nullable
    private IWorkTaskSource source;
    private Step step = Step.TO_PICKUP;
    private ItemStack carried = ItemStack.EMPTY;
    private int pollIn;
    private int ticksOnTask;

    public WorkTaskGoal(TownVillager villager) {
        super(villager, Activity.WORK);
        pollIn = villager.getRandom().nextInt(POLL_COOLDOWN) + 1; // stagger villagers that spawn together (#116)
    }

    @Override
    public boolean canUse() {
        if (!inActivity() || --pollIn > 0) return false;
        pollIn = POLL_COOLDOWN;
        VillagerProfile p = profile().orElse(null);
        if (p == null || p.getVillageId() == null || p.isAway() || p.getProfession() == ProfessionType.UNEMPLOYED) {
            return false;
        }
        return claimBest(p);
    }

    @Override
    public boolean canContinueToUse() {
        return task != null;
    }

    @Override
    public void start() {
        ticksOnTask = 0;
        step = task != null && task.from() != null ? Step.TO_PICKUP : Step.TO_DROP;
        carried = ItemStack.EMPTY;
    }

    @Override
    public void tick() {
        if (task == null) return;
        if (++ticksOnTask > TASK_TIMEOUT || !inActivity()) {
            finish(TaskResult.ABANDONED);
            return;
        }
        if (isStuck()) {
            finish(TaskResult.FAILED);
            return;
        }
        switch (step) {
            case TO_PICKUP -> {
                if (walkTo(task.from(), 2.2, 0.6)) pickUp();
            }
            case TO_DROP -> {
                double reach = task.kind() == TaskKind.BUILD_PLACE ? 3.5 : 2.2;
                if (walkTo(task.to(), reach, 0.6)) dropOff();
            }
        }
    }

    @Override
    public void stop() {
        super.stop();
        if (task != null) finish(TaskResult.ABANDONED);
    }

    private boolean claimBest(VillagerProfile p) {
        WorkTask best = null;
        IWorkTaskSource bestSource = null;
        for (IWorkTaskSource s : HearthServices.workTaskSources()) {
            WorkTask t;
            try {
                t = s.claimNext(level(), p.getVillageId(), p.getVillagerId(), p.getProfession(), villager.blockPosition()).orElse(null);
            } catch (RuntimeException e) {
                HearthAndCrownMod.LOGGER.error("Work task source {} failed", s.getClass().getName(), e);
                continue;
            }
            if (t == null) continue;
            if (t.kind() == TaskKind.CUSTOM) {
                // CUSTOM work is done by the source's own goal (IVillagerGoalProvider), not here.
                s.complete(t.taskId(), p.getVillagerId(), TaskResult.ABANDONED);
            } else if (best == null || t.priority() > best.priority()) {
                if (best != null) bestSource.complete(best.taskId(), p.getVillagerId(), TaskResult.ABANDONED);
                best = t;
                bestSource = s;
            } else {
                s.complete(t.taskId(), p.getVillagerId(), TaskResult.ABANDONED);
            }
        }
        task = best;
        source = bestSource;
        return task != null;
    }

    private void pickUp() {
        IItemHandler from = Containers.at(level(), task.from());
        if (from == null || task.stack().isEmpty()) {
            finish(TaskResult.FAILED);
            return;
        }
        carried = Containers.extract(from, s -> ItemStack.isSameItemSameComponents(s, task.stack()), task.stack().getCount());
        if (carried.isEmpty()) {
            finish(TaskResult.FAILED);
            return;
        }
        villager.swing(InteractionHand.MAIN_HAND);
        villager.setItemInHand(InteractionHand.MAIN_HAND, carried.copyWithCount(1));
        step = Step.TO_DROP;
    }

    private void dropOff() {
        switch (task.kind()) {
            case HAUL -> {
                IItemHandler to = Containers.at(level(), task.to());
                if (to == null) {
                    returnCarried();
                    finish(TaskResult.FAILED);
                    return;
                }
                ItemStack left = Containers.insert(to, carried);
                carried = ItemStack.EMPTY;
                if (!left.isEmpty()) {
                    carried = left;
                    returnCarried();
                }
                villager.swing(InteractionHand.MAIN_HAND);
                finish(left.isEmpty() ? TaskResult.SUCCESS : TaskResult.FAILED);
            }
            case BUILD_FETCH -> {
                // Materials stay with the builder; the source queues the matching BUILD_PLACE.
                villager.getInventory().addItem(carried);
                carried = ItemStack.EMPTY;
                finish(TaskResult.SUCCESS);
            }
            case BUILD_PLACE -> place();
            default -> finish(TaskResult.ABANDONED);
        }
    }

    private void place() {
        BlockState state = task.placeState();
        BlockPos at = task.to();
        if (state == null) {
            finish(TaskResult.FAILED);
            return;
        }
        if (level().getBlockState(at).equals(state)) {
            finish(TaskResult.SUCCESS);
            return;
        }
        if (!task.stack().isEmpty() && Containers.takeFromInventory(villager.getInventory(), task.stack(), 1).isEmpty()) {
            finish(TaskResult.FAILED);
            return;
        }
        level().setBlock(at, state, 3);
        level().playSound(null, at, state.getSoundType().getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        villager.swing(InteractionHand.MAIN_HAND);
        finish(TaskResult.SUCCESS);
    }

    /** Puts undeliverable items back where they came from, or keeps them in the villager's pack. */
    private void returnCarried() {
        if (carried.isEmpty()) return;
        IItemHandler from = task.from() == null ? null : Containers.at(level(), task.from());
        if (from != null) carried = Containers.insert(from, carried);
        if (!carried.isEmpty()) carried = villager.getInventory().addItem(carried);
        if (!carried.isEmpty()) villager.spawnAtLocation(carried);
        carried = ItemStack.EMPTY;
    }

    private void finish(TaskResult result) {
        WorkTask done = task;
        IWorkTaskSource from = source;
        task = null;
        source = null;
        villager.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (result != TaskResult.SUCCESS && !carried.isEmpty()) returnCarried();
        if (done == null || from == null) return;
        try {
            from.complete(done.taskId(), villager.getUUID(), result);
        } catch (RuntimeException e) {
            HearthAndCrownMod.LOGGER.error("Work task source {} failed on complete", from.getClass().getName(), e);
        }
        if (result == TaskResult.SUCCESS) {
            profile().ifPresent(p -> {
                Mentoring.awardWork(villager, p, XP_PER_TASK);
                VillagerModule.REGISTRY.markDirty();
            });
            pollIn = 0;
        }
    }
}
