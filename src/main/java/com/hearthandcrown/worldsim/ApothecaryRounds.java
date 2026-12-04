package com.hearthandcrown.worldsim;

import com.hearthandcrown.ai.schedule.Activity;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.task.IVillagerGoalProvider;
import com.hearthandcrown.production.Storage;
import com.hearthandcrown.production.WorkshopStorage;
import com.hearthandcrown.villager.TownVillager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;

/**
 * Apothecaries take a herbal remedy from an apothecary room's output storage, walk to a sick
 * villager of their village and cure them (#99). Interrupts the schedule (priority 2) while awake.
 */
@EventBusSubscriber(modid = "hearthandcrown", bus = EventBusSubscriber.Bus.MOD)
public final class ApothecaryRounds implements IVillagerGoalProvider {

    static final int PRIORITY = 2;
    private static final int SEARCH_INTERVAL = 40;
    private static final double PATIENT_RANGE = 64;
    private static final double REACH = 2.5 * 2.5;

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        HearthServices.registerGoalProvider(new ApothecaryRounds());
    }

    @Override
    public void addGoals(PathfinderMob villager, GoalSelector goals, GoalSelector targets, IVillagerProfile profile) {
        if (profile.getProfession() == ProfessionType.APOTHECARY && villager.level() instanceof ServerLevel level) {
            goals.addGoal(PRIORITY, new Rounds(level, villager, profile));
        }
    }

    static final class Rounds extends Goal {
        private final ServerLevel level;
        private final PathfinderMob mob;
        private final IVillagerProfile profile;
        @Nullable
        private UUID patient;
        @Nullable
        private BlockPos pharmacy;
        private boolean carrying;
        private int nextSearch;
        private int timeout;

        Rounds(ServerLevel level, PathfinderMob mob, IVillagerProfile profile) {
            this.level = level;
            this.mob = mob;
            this.profile = profile;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (mob.tickCount < nextSearch || mob.isBaby() || asleep()) return false;
            nextSearch = mob.tickCount + SEARCH_INTERVAL;
            UUID village = villageOf(profile.getVillagerId());
            if (village == null) return false;
            patient = findPatient(village);
            if (patient == null) return false;
            pharmacy = findRemedy(village);
            return pharmacy != null;
        }

        @Override
        public boolean canContinueToUse() {
            return patient != null && timeout > 0 && !asleep()
                    && DisasterLedger.get(level).sick.containsKey(patient) && patientEntity() != null;
        }

        @Override
        public void start() {
            carrying = false;
            timeout = 20 * 90;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            timeout--;
            Entity target = patientEntity();
            if (target == null) return;
            if (!carrying) {
                if (walkTo(pharmacy.getCenter(), pharmacy)) {
                    Storage storage = Storage.at(level, pharmacy);
                    if (storage == null || !takeRemedy(storage)) {
                        patient = null; // stock gone; look again later
                        return;
                    }
                    carrying = true;
                    mob.swing(InteractionHand.MAIN_HAND);
                    level.playSound(null, pharmacy, SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 0.6f, 1.2f);
                }
            } else {
                mob.getLookControl().setLookAt(target, 30, 30);
                if (walkTo(target.position(), target.blockPosition())) {
                    mob.swing(InteractionHand.MAIN_HAND);
                    VillageDisasters.cure(level, patient);
                    level.playSound(null, target.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.8f, 1f);
                    if (target instanceof TownVillager cured) {
                        cured.showThought(com.hearthandcrown.villager.Thought.HAPPY, 80);
                    }
                    patient = null;
                }
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            patient = null;
            pharmacy = null;
            carrying = false; // an unused remedy is lost; cheap and keeps the economy honest
        }

        /** Walks towards {@code at}; true once within reach. */
        private boolean walkTo(net.minecraft.world.phys.Vec3 at, BlockPos pos) {
            if (mob.distanceToSqr(at) <= REACH) {
                mob.getNavigation().stop();
                return true;
            }
            if (mob.getNavigation().isDone() || mob.tickCount % 20 == 0) {
                mob.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.65);
            }
            return false;
        }

        private boolean asleep() {
            return mob instanceof TownVillager tv && (tv.getActivity() == Activity.SLEEP || tv.isSleeping());
        }

        @Nullable
        private Entity patientEntity() {
            if (patient == null) return null;
            Entity e = level.getEntity(patient);
            return e != null && e.isAlive() && e.distanceToSqr(mob) <= PATIENT_RANGE * PATIENT_RANGE ? e : null;
        }

        @Nullable
        private UUID findPatient(UUID village) {
            UUID best = null;
            double bestDist = PATIENT_RANGE * PATIENT_RANGE;
            for (Map.Entry<UUID, DisasterLedger.Illness> e : DisasterLedger.get(level).sick.entrySet()) {
                if (!village.equals(e.getValue().village()) || e.getKey().equals(profile.getVillagerId())) continue;
                Entity sick = level.getEntity(e.getKey());
                if (sick == null || !sick.isAlive()) continue;
                double d = sick.distanceToSqr(mob);
                if (d < bestDist) {
                    best = e.getKey();
                    bestDist = d;
                }
            }
            return best;
        }

        /** Output storage of an apothecary room in the village that holds a remedy. */
        @Nullable
        private BlockPos findRemedy(UUID village) {
            for (var room : HearthServices.buildingsOrStub().getRooms(village, RoomType.APOTHECARY)) {
                var ports = WorkshopStorage.ports(level, room).orElse(null);
                if (ports == null) continue;
                Storage out = ports.output();
                for (int i = 0; i < out.getContainerSize(); i++) {
                    if (VillageDisasters.isRemedy(out.getItem(i))) return out.getBlockPos();
                }
            }
            return null;
        }

        private static boolean takeRemedy(Storage storage) {
            for (int i = 0; i < storage.getContainerSize(); i++) {
                if (VillageDisasters.isRemedy(storage.getItem(i))) {
                    storage.removeItem(i, 1);
                    storage.setChanged();
                    return true;
                }
            }
            return false;
        }

        @Nullable
        private UUID villageOf(UUID villager) {
            if (mob instanceof TownVillager tv) {
                UUID own = tv.profile().map(p -> p.getVillageId()).orElse(null);
                if (own != null) return own;
            }
            var illness = DisasterLedger.get(level).sick.get(villager);
            if (illness != null) return illness.village();
            return HearthServices.buildingsOrStub().getHome(villager).map(r -> r.villageId())
                    .or(() -> HearthServices.villagesOrStub().getNearestVillage(level, mob.blockPosition(), 160)
                            .map(v -> v.villageId()))
                    .orElse(null);
        }
    }
}
