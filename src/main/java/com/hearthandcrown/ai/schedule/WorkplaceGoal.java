package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.social.Mentoring;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Work shift without a task: go to the claimed workplace room and work there.
 * Workshops run one production step (GPT's recipes) per work cycle; farmers harvest and replant
 * ripe crops inside their farm; lumberjacks fell nearby trees and miners dig nearby rock (#59). Other outdoor jobs work in place
 * with the arm animation until their physical tasks land.
 */
public class WorkplaceGoal extends ScheduledGoal {

    private static final int CYCLE = 20;
    private static final int XP_PER_CRAFT = 6;
    private static final int XP_PER_HARVEST = 1;

    @Nullable
    private RoomInstance room;
    @Nullable
    private BlockPos spot;
    private int workedTicks;
    private int cycle;
    private int recheckIn;
    @Nullable
    private BlockPos crop;
    private long commuteDay = -1;
    private long commuteStart = -1;

    public WorkplaceGoal(TownVillager villager) {
        super(villager, Activity.WORK);
        recheckIn = villager.getRandom().nextInt(100) + 1; // stagger (#116)
    }

    @Override
    public boolean canUse() {
        if (!inActivity() || --recheckIn > 0) return false;
        recheckIn = 100;
        room = findWorkplace();
        return room != null;
    }

    @Override
    public boolean canContinueToUse() {
        return inActivity() && room != null && !isStuck();
    }

    @Override
    public void start() {
        spot = randomSpotIn(room);
        workedTicks = 0;
        crop = null;
        long day = level().getDayTime() / 24000L;
        if (day != commuteDay && !isMobileJob()) {
            commuteDay = day;
            commuteStart = inside(room, villager.blockPosition()) ? -1 : level().getGameTime();
        }
    }

    /** First arrival of the day ends the commute measurement (#20). */
    private void arrived() {
        if (commuteStart < 0) return;
        Commute.record(villager, (int) ((level().getGameTime() - commuteStart) / 20L));
        commuteStart = -1;
    }

    /** Haulers and builders walk all day by design; their commute is not counted. */
    private boolean isMobileJob() {
        return profile().map(p -> p.getProfession() == ProfessionType.HAULER || p.getProfession() == ProfessionType.BUILDER)
                .orElse(true);
    }

    @Override
    public void stop() {
        super.stop();
        room = null;
        crop = null;
    }

    @Override
    public void tick() {
        if (room == null) return;
        if (inside(room, villager.blockPosition())) arrived();
        if (room.type() == RoomType.FARM) {
            tickFarm();
            return;
        }
        if (room.type() == RoomType.LUMBER_CAMP || room.type() == RoomType.MINE) {
            tickGather();
            return;
        }
        if (!inside(room, villager.blockPosition())) {
            walkTo(spot, 1.5, 0.6);
            return;
        }
        if (villager.getRandom().nextInt(300) == 0) spot = randomSpotIn(room);
        if (!isNear(spot, 1.5)) walkTo(spot, 1.5, 0.45);
        if (++cycle % CYCLE != 0) return;
        workedTicks += CYCLE;
        villager.swing(InteractionHand.MAIN_HAND);
        VillagerProfile p = profile().orElse(null);
        if (p == null || room.type().isOutdoor()) return;
        ProductionBridge.Outcome outcome = ProductionBridge.work(level(), room, p, workedTicks);
        if (outcome == ProductionBridge.Outcome.CRAFTED) {
            workedTicks = 0;
            Mentoring.awardWork(villager, p, XP_PER_CRAFT);
            VillagerModule.REGISTRY.markDirty();
        } else if (outcome == ProductionBridge.Outcome.IDLE) {
            workedTicks = 0;
        }
    }

    // --- lumber camp & mine (#59) -----------------------------------------------------------

    @Nullable
    private BlockPos gatherTarget;
    private int chopProgress;

    private void tickGather() {
        boolean lumber = room.type() == RoomType.LUMBER_CAMP;
        if (gatherTarget != null && !stillThere(lumber)) gatherTarget = null;
        if (gatherTarget == null) {
            if (++cycle % 40 == 0) {
                gatherTarget = lumber ? Gathering.findTree(level(), room, villager.blockPosition())
                        : Gathering.findRock(level(), room, villager.blockPosition());
                chopProgress = 0;
            }
            if (gatherTarget == null && !inside(room, villager.blockPosition())) walkTo(spot, 1.5, 0.6);
            return;
        }
        if (!walkTo(gatherTarget, 2.5, 0.55)) return;
        villager.getLookControl().setLookAt(gatherTarget.getX() + 0.5, gatherTarget.getY() + 0.5, gatherTarget.getZ() + 0.5);
        if (++chopProgress % 6 == 0) villager.swing(InteractionHand.MAIN_HAND);
        int skill = profile().map(p -> p.getSkillLevel(p.getProfession())).orElse(1);
        int needed = Math.max(8, 30 - skill / 4); // goal ticks; skilled workers are faster
        if (chopProgress < needed) return;
        List<ItemStack> drops = lumber ? Gathering.fell(level(), gatherTarget, villager)
                : Gathering.mine(level(), gatherTarget, villager);
        IItemHandler chest = findChest(room);
        for (ItemStack drop : drops) {
            ItemStack left = chest != null ? Containers.insert(chest, drop) : drop;
            if (!left.isEmpty()) villager.spawnAtLocation(left);
        }
        profile().ifPresent(p -> {
            Mentoring.awardWork(villager, p, XP_PER_HARVEST);
            VillagerModule.REGISTRY.markDirty();
        });
        gatherTarget = null;
        chopProgress = 0;
    }

    private boolean stillThere(boolean lumber) {
        BlockState s = level().getBlockState(gatherTarget);
        return lumber ? s.is(net.minecraft.tags.BlockTags.LOGS) : Gathering.isMineable(s);
    }

    // --- farming ---------------------------------------------------------------------------

    private void tickFarm() {
        if (crop == null || !isRipe(crop)) {
            if (++cycle % 40 == 0) crop = findRipeCrop(room);
            if (crop == null) {
                if (!inside(room, villager.blockPosition())) walkTo(spot, 1.5, 0.6);
                return;
            }
        }
        if (walkTo(crop, 1.8, 0.55)) {
            harvest(crop);
            crop = null;
        }
    }

    private void harvest(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        if (!(state.getBlock() instanceof CropBlock cropBlock)) return;
        List<ItemStack> drops = Block.getDrops(state, level(), pos, null, villager, ItemStack.EMPTY);
        level().destroyBlock(pos, false, villager);
        level().setBlock(pos, cropBlock.getStateForAge(0), 3); // replant
        IItemHandler chest = findChest(room);
        for (ItemStack drop : drops) {
            ItemStack left = chest != null ? Containers.insert(chest, drop) : drop;
            if (!left.isEmpty()) villager.spawnAtLocation(left);
        }
        villager.swing(InteractionHand.MAIN_HAND);
        profile().ifPresent(p -> {
            Mentoring.awardWork(villager, p, XP_PER_HARVEST);
            VillagerModule.REGISTRY.markDirty();
        });
    }

    private boolean isRipe(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        return state.getBlock() instanceof CropBlock c && c.isMaxAge(state);
    }

    @Nullable
    private BlockPos findRipeCrop(RoomInstance farm) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(farm.minCorner(), farm.maxCorner())) {
            if (isRipe(p)) {
                double d = p.distSqr(villager.blockPosition());
                if (d < bestDist) {
                    bestDist = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    @Nullable
    private IItemHandler findChest(RoomInstance r) {
        for (BlockPos p : BlockPos.betweenClosed(r.minCorner(), r.maxCorner())) {
            IItemHandler h = Containers.at(level(), p);
            if (h != null) return h;
        }
        return null;
    }

    // --- helpers ---------------------------------------------------------------------------

    @Nullable
    private RoomInstance findWorkplace() {
        VillagerProfile p = profile().orElse(null);
        if (p == null || p.getVillageId() == null || p.isAway()) return null;
        ProfessionType job = p.getProfession();
        if (job == ProfessionType.UNEMPLOYED) return null;
        var buildings = HearthServices.buildingsOrStub();
        RoomInstance current = buildings.getWorkplace(p.getVillagerId()).orElse(null);
        if (current != null && current.valid() && job.workplace().map(t -> t == current.type()).orElse(false)) {
            return current;
        }
        return buildings.claimWorkplace(p.getVillageId(), p.getVillagerId(), job).orElse(null);
    }

    private BlockPos randomSpotIn(RoomInstance r) {
        int x = r.minCorner().getX() + villager.getRandom().nextInt(Math.max(1, r.maxCorner().getX() - r.minCorner().getX() + 1));
        int z = r.minCorner().getZ() + villager.getRandom().nextInt(Math.max(1, r.maxCorner().getZ() - r.minCorner().getZ() + 1));
        return new BlockPos(x, r.minCorner().getY() + 1, z);
    }

    private static boolean inside(RoomInstance r, BlockPos pos) {
        return pos.getX() >= r.minCorner().getX() && pos.getX() <= r.maxCorner().getX()
                && pos.getZ() >= r.minCorner().getZ() && pos.getZ() <= r.maxCorner().getZ()
                && pos.getY() >= r.minCorner().getY() - 1 && pos.getY() <= r.maxCorner().getY() + 1;
    }
}
