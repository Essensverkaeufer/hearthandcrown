package com.hearthandcrown.ai.test;

import com.hearthandcrown.ai.schedule.Activity;
import com.hearthandcrown.ai.schedule.DailySchedule;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.api.task.IWorkTaskSource;
import com.hearthandcrown.api.task.TaskKind;
import com.hearthandcrown.api.task.TaskResult;
import com.hearthandcrown.api.task.WorkTask;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Daily routine and physical task tests (#14). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScheduleGameTests {

    private ScheduleGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void dailyScheduleSlots(GameTestHelper helper) {
        // day time 0 = 06:00
        check(helper, List.of(), 500, Activity.WAKE);              // 06:30
        check(helper, List.of(), 2000, Activity.WORK);             // 08:00
        check(helper, List.of(), 12000, Activity.SOCIAL);          // 18:00
        check(helper, List.of(), 18000, Activity.SLEEP);           // 00:00
        check(helper, List.of(Trait.EARLY_BIRD), 22000, Activity.WAKE); // 04:00, early birds rise 2h early
        check(helper, List.of(Trait.EARLY_BIRD), 23000, Activity.WORK); // 05:00, and start work at 05:00
        check(helper, List.of(Trait.NIGHT_OWL), 15500, Activity.SOCIAL); // 21:30, night owls stay up
        check(helper, List.of(Trait.WORKAHOLIC), 12000, Activity.WORK);  // 18:00, still working
        check(helper, List.of(Trait.LAZY), 10000, Activity.SOCIAL);      // 16:00, already off
        helper.succeed();
    }

    private static void check(GameTestHelper helper, List<Trait> traits, long time, Activity expected) {
        Activity got = DailySchedule.at(traits, time);
        helper.assertTrue(got == expected, traits + " at " + time + ": expected " + expected + " got " + got);
    }

    /** A hauler takes a HAUL task from a registered source and physically moves the items. */
    @GameTest(template = "test_floor", timeoutTicks = 600)
    public static void haulerCarriesTask(GameTestHelper helper) {
        helper.getLevel().setDayTime(2000); // 08:00 - work shift
        BlockPos fromRel = new BlockPos(0, 2, 0);
        BlockPos toRel = new BlockPos(4, 2, 4);
        helper.setBlock(fromRel, Blocks.CHEST);
        helper.setBlock(toRel, Blocks.CHEST);
        ChestBlockEntity from = (ChestBlockEntity) helper.getBlockEntity(fromRel);
        ChestBlockEntity to = (ChestBlockEntity) helper.getBlockEntity(toRel);
        from.setItem(0, new ItemStack(Items.BREAD, 5));

        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        UUID village = UUID.randomUUID();
        helper.runAfterDelay(2, () -> {
            VillagerProfile p = villager.profile().orElseThrow();
            p.setVillageId(village);
            p.setProfession(ProfessionType.HAULER);
            p.setTraits(java.util.List.of()); // Lazy/Night Owl would still be off shift at 08:00
            OneShotSource.INSTANCE.offer(villager.getUUID(), new WorkTask(UUID.randomUUID(), village, TaskKind.HAUL,
                    helper.absolutePos(fromRel), helper.absolutePos(toRel), new ItemStack(Items.BREAD, 5), null, null, 10));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(to.getItem(0).is(Items.BREAD) && to.getItem(0).getCount() == 5,
                    "bread not delivered, target has " + to.getItem(0) + "; villager " + villager.getActivity()
                            + " at " + helper.relativePos(villager.blockPosition()) + ", result "
                            + OneShotSource.INSTANCE.result(villager.getUUID()) + ", goals "
                            + villager.goalSelectorRunning() + ", time " + helper.getLevel().getDayTime());
            helper.assertTrue(from.getItem(0).isEmpty(), "source chest not emptied");
            helper.assertTrue(OneShotSource.INSTANCE.result(villager.getUUID()) == TaskResult.SUCCESS,
                    "source not told SUCCESS: " + OneShotSource.INSTANCE.result(villager.getUUID()));
        });
    }

    /** Test task source: hands one queued task to one specific villager and records the result. */
    private static final class OneShotSource implements IWorkTaskSource {
        static final OneShotSource INSTANCE = new OneShotSource();
        private final Map<UUID, WorkTask> offers = new ConcurrentHashMap<>();
        private final Map<UUID, TaskResult> results = new ConcurrentHashMap<>();
        private boolean registered;

        void offer(UUID villager, WorkTask task) {
            if (!registered) {
                HearthServices.registerWorkTaskSource(this);
                registered = true;
            }
            offers.put(villager, task);
        }

        TaskResult result(UUID villager) {
            return results.get(villager);
        }

        @Override
        public Optional<WorkTask> claimNext(ServerLevel level, UUID villageId, UUID villagerId, ProfessionType job, BlockPos near) {
            return Optional.ofNullable(offers.remove(villagerId));
        }

        @Override
        public void complete(UUID taskId, UUID villagerId, TaskResult result) {
            results.put(villagerId, result);
        }
    }
}
