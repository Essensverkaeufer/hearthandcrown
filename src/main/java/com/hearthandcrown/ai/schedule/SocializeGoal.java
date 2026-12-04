package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.villager.social.SocialGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Evening: head to the tavern, a market or the village center, mill about and chat with other
 * villagers nearby. Chatting gives a small "socialized" mood boost; affinity changes come with
 * the social graph (#22).
 */
public class SocializeGoal extends ScheduledGoal {

    private static final double CHAT_RANGE = 4.0;

    @Nullable
    private BlockPos hangout;
    @Nullable
    private BlockPos wanderTo;
    private int chatIn;

    public SocializeGoal(TownVillager villager) {
        super(villager, Activity.SOCIAL);
    }

    /** Sick villagers skip the evening chats (#73). */
    @Override
    protected boolean inActivity() {
        return super.inActivity() && !HearthServices.worldSimOrStub().isSick(villager.getUUID());
    }

    @Override
    public boolean canUse() {
        if (!inActivity() || villager.getRandom().nextInt(20) != 0) return false;
        hangout = pickHangout();
        return hangout != null;
    }

    @Override
    public boolean canContinueToUse() {
        return inActivity() && hangout != null && !isStuck();
    }

    @Override
    public void start() {
        wanderTo = hangout;
        chatIn = 100 + villager.getRandom().nextInt(200);
    }

    @Override
    public void tick() {
        if (hangout == null || wanderTo == null) return;
        if (walkTo(wanderTo, 1.5, 0.5) && villager.getRandom().nextInt(80) == 0) {
            wanderTo = hangout.offset(villager.getRandom().nextInt(7) - 3, 0, villager.getRandom().nextInt(7) - 3);
        }
        if (--chatIn <= 0) {
            chatIn = 200 + villager.getRandom().nextInt(200);
            chat();
        }
    }

    private void chat() {
        List<TownVillager> near = level().getEntitiesOfClass(TownVillager.class,
                villager.getBoundingBox().inflate(CHAT_RANGE), v -> v != villager && v.isAlive() && !v.isSleeping() && !v.isBaby());
        if (near.isEmpty()) return;
        TownVillager other = near.get(villager.getRandom().nextInt(near.size()));
        villager.getLookControl().setLookAt(other, 30f, 30f);
        other.getLookControl().setLookAt(villager, 30f, 30f);
        villager.playSound(SoundEvents.VILLAGER_AMBIENT, 0.6f, villager.getVoicePitch());
        VillagerProfile me = profile().orElse(null);
        VillagerProfile them = other.profile().orElse(null);
        if (me == null || them == null) return;
        SocialGraph.ChatOutcome outcome = SocialGraph.chat(level(), me, them, villager.getRandom());
        Thought bubble = outcome == SocialGraph.ChatOutcome.ARGUMENT ? Thought.ATTENTION : Thought.SOCIAL;
        villager.showThought(bubble, 60);
        other.showThought(bubble, 60);
        if (outcome == SocialGraph.ChatOutcome.ARGUMENT) {
            villager.playSound(SoundEvents.VILLAGER_NO, 0.6f, villager.getVoicePitch());
        }
    }

    @Nullable
    private BlockPos pickHangout() {
        VillagerProfile p = profile().orElse(null);
        if (p == null || p.getVillageId() == null) return null;
        var buildings = HearthServices.buildingsOrStub();
        List<RoomInstance> places = new ArrayList<>();
        buildings.getRooms(p.getVillageId(), RoomType.TAVERN).stream().filter(RoomInstance::valid).forEach(places::add);
        buildings.getRooms(p.getVillageId(), RoomType.MARKET).stream().filter(RoomInstance::valid).forEach(places::add);
        if (!places.isEmpty()) {
            RoomInstance r = places.get(villager.getRandom().nextInt(places.size()));
            return new BlockPos((r.minCorner().getX() + r.maxCorner().getX()) / 2, r.minCorner().getY() + 1,
                    (r.minCorner().getZ() + r.maxCorner().getZ()) / 2);
        }
        return HearthServices.villagesOrStub().getVillage(level(), p.getVillageId()).map(v -> v.centerPos()).orElse(null);
    }
}
