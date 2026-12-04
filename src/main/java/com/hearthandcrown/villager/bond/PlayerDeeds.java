package com.hearthandcrown.villager.bond;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.List;
import java.util.UUID;

/**
 * Villagers remember how a player treats them and their neighbours (#112): hitting or killing a
 * villager costs bond, saving one from a monster earns it. Witnesses must see it happen.
 */
public final class PlayerDeeds {

    public static final int HIT_VICTIM = -20;
    public static final int HIT_WITNESS = -5;
    public static final int KILL_VILLAGE = -30;
    public static final int RESCUE_TARGET = 5;
    public static final int RESCUE_WITNESS = 2;
    static final double WITNESS_RANGE = 16;

    private PlayerDeeds() {
    }

    /** A player hurt a TownVillager. */
    public static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof TownVillager victim) || !(victim.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof Player player) || event.getNewDamage() <= 0) {
            return;
        }
        UUID id = player.getUUID();
        victim.profile().ifPresent(p -> PlayerBond.addBond(p, id, HIT_VICTIM));
        victim.showThought(Thought.ANGRY, 120);
        for (TownVillager w : witnesses(level, victim)) {
            w.profile().ifPresent(p -> PlayerBond.addBond(p, id, HIT_WITNESS));
            w.showThought(Thought.ANGRY, 80);
        }
    }

    /** A player killed a TownVillager, or killed a monster that was hunting one. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof Player player)) {
            return;
        }
        UUID id = player.getUUID();
        if (event.getEntity() instanceof TownVillager dead) {
            UUID village = dead.profile().map(VillagerProfile::getVillageId).orElse(null);
            if (village == null) return;
            for (IVillagerProfile other : HearthServices.villagerRegistryOrStub().getVillagers(village)) {
                if (!other.getVillagerId().equals(dead.getUUID()) && other instanceof VillagerProfile p) {
                    PlayerBond.addBond(p, id, KILL_VILLAGE);
                }
            }
            return;
        }
        if (event.getEntity() instanceof Mob monster && monster.getTarget() instanceof TownVillager saved && saved.isAlive()) {
            saved.profile().ifPresent(p -> PlayerBond.addBond(p, id, RESCUE_TARGET));
            saved.showThought(Thought.HAPPY, 80);
            for (TownVillager w : witnesses(level, saved)) {
                w.profile().ifPresent(p -> PlayerBond.addBond(p, id, RESCUE_WITNESS));
            }
        }
    }

    /** Other adult villagers within 16 blocks who can see {@code subject}. */
    static List<TownVillager> witnesses(ServerLevel level, LivingEntity subject) {
        return level.getEntitiesOfClass(TownVillager.class, subject.getBoundingBox().inflate(WITNESS_RANGE),
                v -> v != subject && v.isAlive() && !v.isBaby() && v.hasLineOfSight(subject));
    }

    public static void register(net.neoforged.bus.api.IEventBus gameBus) {
        gameBus.addListener(PlayerDeeds::onDamage);
        gameBus.addListener(PlayerDeeds::onDeath);
    }
}
