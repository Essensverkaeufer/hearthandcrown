package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.task.IVillagerGoalProvider;
import com.hearthandcrown.api.task.IWorkTaskSource;
import com.hearthandcrown.api.task.TaskKind;
import com.hearthandcrown.api.task.TaskResult;
import com.hearthandcrown.api.task.WorkTask;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Custom work source and physical goal for retrieving water and extinguishing village fires. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class BucketBrigade implements IWorkTaskSource, IVillagerGoalProvider {
    private static final BucketBrigade INSTANCE = new BucketBrigade();
    private static final ResourceLocation JOB = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "bucket_brigade");
    private static final long CLAIM_DURATION = 320;
    private static final long SEARCH_INTERVAL = 40;
    private final Map<UUID, Claim> claims = new HashMap<>();
    private final Map<UUID, Long> nextSearch = new HashMap<>();

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        HearthServices.registerGoalProvider(INSTANCE);
    }

    @SubscribeEvent
    public static void reset(ServerStoppedEvent event) {
        INSTANCE.claims.clear();
        INSTANCE.nextSearch.clear();
    }

    @Override
    public Optional<WorkTask> claimNext(ServerLevel level, UUID village, UUID citizen, ProfessionType job, BlockPos near) {
        if (level != level.getServer().overworld() || HearthServices.villagerRegistryOrStub().isAway(citizen)) {
            return Optional.empty();
        }
        BlockPos origin = DisasterLedger.get(level).fires.get(village);
        if (origin == null || !level.hasChunkAt(origin) || origin.distSqr(near) > 48 * 48) {
            return Optional.empty();
        }
        long now = level.getGameTime();
        claims.values().removeIf(claim -> claim.expires() <= now);
        nextSearch.values().removeIf(tick -> tick <= now);
        if (nextSearch.containsKey(citizen) || claims.values().stream().anyMatch(claim -> claim.citizen().equals(citizen))) {
            return Optional.empty();
        }
        nextSearch.put(citizen, now + SEARCH_INTERVAL);
        var target = VillageDisasters.firePositions(level, origin).stream()
                .filter(pos -> claims.values().stream().noneMatch(claim -> claim.fire().equals(pos)))
                .min(Comparator.comparingDouble(near::distSqr));
        if (target.isEmpty()) {
            return Optional.empty();
        }
        BlockPos fire = target.orElseThrow();
        // Water sources stay in the world. The job carries a bucket animation,
        // not an item that can enter player or villager inventory.
        return waterNear(level, fire, near).map(water -> {
            UUID id = UUID.randomUUID();
            claims.put(id, new Claim(citizen, fire, now + CLAIM_DURATION));
            return new WorkTask(id, village, TaskKind.CUSTOM, water, fire, Items.WATER_BUCKET.getDefaultInstance(),
                    null, JOB, 100);
        });
    }

    @Override
    public void complete(UUID taskId, UUID citizen, TaskResult result) {
        Claim claim = claims.get(taskId);
        if (claim != null && claim.citizen().equals(citizen)) {
            claims.remove(taskId);
        }
    }

    private static Optional<BlockPos> waterNear(ServerLevel level, BlockPos fire, BlockPos citizen) {
        BlockPos center = new BlockPos(fire.getX(), citizen.getY(), fire.getZ());
        return BlockPos.betweenClosedStream(center.offset(-9, -3, -9), center.offset(9, 3, 9))
                .filter(pos -> level.hasChunkAt(pos) && water(level, pos))
                .map(BlockPos::immutable).min(Comparator.comparingDouble(citizen::distSqr));
    }

    private static boolean water(ServerLevel level, BlockPos pos) {
        var fluid = level.getFluidState(pos);
        return (fluid.is(FluidTags.WATER) && fluid.isSource()) || level.getBlockState(pos).is(Blocks.WATER_CAULDRON);
    }

    @Override
    public void addGoals(PathfinderMob villager, GoalSelector goals, GoalSelector targets, IVillagerProfile profile) {
        if (villager.level() instanceof ServerLevel level && level == level.getServer().overworld()) {
            goals.addGoal(0, new Firefighting(level, villager, profile));
        }
    }

    private record Claim(UUID citizen, BlockPos fire, long expires) {}

    private final class Firefighting extends Goal {
        private final ServerLevel level;
        private final PathfinderMob villager;
        private final IVillagerProfile profile;
        private WorkTask task;
        private boolean filled;

        Firefighting(ServerLevel level, PathfinderMob villager, IVillagerProfile profile) {
            this.level = level;
            this.villager = villager;
            this.profile = profile;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean canUse() {
            if (!villager.isAlive() || villager.isBaby() || DisasterLedger.get(level).fires.isEmpty()) {
                return false;
            }
            UUID id = profile.getVillagerId();
            var village = HearthServices.buildingsOrStub().getHome(id).map(room -> room.villageId())
                    .filter(DisasterLedger.get(level).fires::containsKey)
                    .or(() -> DisasterLedger.get(level).fires.entrySet().stream()
                            .filter(entry -> entry.getValue().distSqr(villager.blockPosition()) <= 48 * 48)
                            .map(Map.Entry::getKey)
                            .filter(town -> HearthServices.villagerRegistryOrStub().getVillagers(town).stream()
                                    .anyMatch(resident -> resident.getVillagerId().equals(id)))
                            .findFirst());
            task = village.flatMap(town -> claimNext(level, town, id, profile.getProfession(), villager.blockPosition()))
                    .orElse(null);
            return task != null;
        }

        @Override public boolean canContinueToUse() {
            if (task == null || !villager.isAlive() || HearthServices.villagerRegistryOrStub().isAway(profile.getVillagerId())) {
                return false;
            }
            Claim claim = claims.get(task.taskId());
            return claim != null && level.getGameTime() < claim.expires() && level.hasChunkAt(task.to());
        }

        @Override public void start() {
            filled = false;
        }

        @Override public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override public void tick() {
            if (!level.getBlockState(task.to()).is(BlockTags.FIRE)) {
                finish(TaskResult.SUCCESS);
                return;
            }
            BlockPos destination = filled ? task.to() : task.from();
            double reach = filled ? 36 : 9;
            if (villager.distanceToSqr(destination.getCenter()) > reach) {
                if (villager.tickCount % 10 == 0) {
                    int height = filled ? villager.getBlockY() : destination.getY();
                    villager.getNavigation().moveTo(destination.getX() + 0.5, height, destination.getZ() + 0.5, 0.65);
                }
                return;
            }
            villager.getNavigation().stop();
            villager.swing(InteractionHand.MAIN_HAND);
            if (!filled) {
                if (!level.hasChunkAt(destination) || !water(level, destination)) {
                    finish(TaskResult.FAILED);
                    return;
                }
                var block = level.getBlockState(destination);
                if (block.is(Blocks.WATER_CAULDRON)) {
                    LayeredCauldronBlock.lowerFillLevel(block, level, destination);
                }
                level.playSound(null, destination, SoundEvents.BUCKET_FILL, SoundSource.NEUTRAL, 1, 1);
                filled = true;
            } else {
                level.removeBlock(destination, false);
                level.playSound(null, destination, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
                com.hearthandcrown.villager.VillageMilestones.awardMembers(level, task.villageId(), "fire_put_out");
                finish(TaskResult.SUCCESS);
            }
        }

        @Override public void stop() {
            finish(TaskResult.ABANDONED);
        }

        private void finish(TaskResult result) {
            villager.getNavigation().stop();
            if (task != null) {
                complete(task.taskId(), profile.getVillagerId(), result);
                task = null;
            }
        }
    }
}
