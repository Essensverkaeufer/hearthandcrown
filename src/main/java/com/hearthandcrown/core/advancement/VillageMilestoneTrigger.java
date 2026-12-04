package com.hearthandcrown.core.advancement;

import com.hearthandcrown.api.HearthMilestones;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.Optional;

/**
 * Custom advancement criterion {@code hearthandcrown:village_milestone} matching a string {@code id}.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public class VillageMilestoneTrigger extends SimpleCriterionTrigger<VillageMilestoneTrigger.TriggerInstance> {
    private static int popCheckCooldown = 0;

    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public void trigger(ServerPlayer player, String milestoneId) {
        this.trigger(player, instance -> instance.matches(milestoneId));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++popCheckCooldown < 100) {
            return;
        }
        popCheckCooldown = 0;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() instanceof ServerLevel level) {
                HearthServices.villagesOrStub()
                        .getNearestVillage(level, player.blockPosition(), VillageSavedData.DEFAULT_RADIUS)
                        .ifPresent(v -> {
                            if (HearthServices.villagerRegistryOrStub().getVillagers(v.villageId()).size() >= 10) {
                                HearthMilestones.award(player, "population_10");
                            }
                        });
            }
        }
    }

    public record TriggerInstance(
            Optional<ContextAwarePredicate> player,
            String id
    ) implements SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
                Codec.STRING.fieldOf("id").forGetter(TriggerInstance::id)
        ).apply(instance, TriggerInstance::new));

        public boolean matches(String milestoneId) {
            return id.equals(milestoneId);
        }
    }
}
