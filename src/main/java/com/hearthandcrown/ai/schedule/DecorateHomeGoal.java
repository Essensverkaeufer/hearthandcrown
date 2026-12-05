package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.villager.HomeDecor;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * Evening: a happy villager (mood >= {@link HomeDecor#MIN_MOOD}) with a home walks there and adds one
 * small decoration, at most once per day (#249). Rooms fill up slowly and stop at the cap.
 */
public class DecorateHomeGoal extends ScheduledGoal {

    public static final String LAST_DAY_TAG = "hearthandcrown:decor_day";
    private static final int TIMEOUT_TICKS = 600;

    @Nullable
    private HomeDecor.Decoration target;
    @Nullable
    private RoomInstance home;
    private int ticks;

    public DecorateHomeGoal(TownVillager villager) {
        super(villager, Activity.SOCIAL);
    }

    @Override
    public boolean canUse() {
        if (!inActivity() || (villager.tickCount / 2 + villager.getId()) % 50 != 0) return false;
        long day = level().getDayTime() / 24000L;
        if (villager.getPersistentData().getLong(LAST_DAY_TAG) == day + 1) return false; // stored +1: 0 = never
        var p = profile().orElse(null);
        if (p == null || p.getHappiness() < HomeDecor.MIN_MOOD) return false;
        if (HearthServices.worldSimOrStub().isSick(villager.getUUID())) return false;
        home = HearthServices.buildingsOrStub().getHome(p.getVillagerId()).filter(RoomInstance::valid).orElse(null);
        if (home == null) return false;
        target = HomeDecor.plan(level(), home, villager.getRandom());
        if (target == null) {
            villager.getPersistentData().putLong(LAST_DAY_TAG, day + 1); // full room: try again tomorrow
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && inActivity() && ticks < TIMEOUT_TICKS && !isStuck();
    }

    @Override
    public void start() {
        ticks = 0;
    }

    @Override
    public void tick() {
        ticks++;
        if (target == null || home == null) return;
        if (!walkTo(target.pos(), 2.0, 0.5)) return;
        villager.getLookControl().setLookAt(target.pos().getX() + 0.5, target.pos().getY(), target.pos().getZ() + 0.5);
        if (placeNow()) {
            villager.showThought(Thought.HAPPY, 60);
        }
        target = null;
    }

    /** Places the planned decoration if its spot is still free; marks today as done either way. */
    private boolean placeNow() {
        villager.getPersistentData().putLong(LAST_DAY_TAG, level().getDayTime() / 24000L + 1);
        if (target == null || home == null || !level().getBlockState(target.pos()).isAir()
                || HomeDecor.countDecorations(level(), home) >= HomeDecor.CAP_PER_ROOM) {
            return false;
        }
        level().setBlock(target.pos(), target.state(), 3);
        level().playSound(null, target.pos(), target.state().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8f, 1f);
        villager.playSound(SoundEvents.VILLAGER_YES, 0.5f, villager.getVoicePitch());
        return true;
    }

    @Override
    public void stop() {
        super.stop();
        target = null;
        home = null;
    }
}
