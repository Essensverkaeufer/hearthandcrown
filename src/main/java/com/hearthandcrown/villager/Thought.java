package com.hearthandcrown.villager;

import com.hearthandcrown.ai.schedule.Activity;
import com.hearthandcrown.ai.schedule.EatGoal;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.NeedStatus;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.villager.profile.VillagerProfile;

import java.util.Locale;

/**
 * Thought bubble shown above a villager's head; each has a 16x16 icon at
 * {@code assets/hearthandcrown/textures/entity/thought/<name>.png}.
 */
public enum Thought {
    NONE, HUNGRY, THIRSTY, HOMELESS, NEEDS_TOOL, SOCIAL, HAPPY, ATTENTION, SLEEPY, SICK, ALARM, ANGRY;

    public String textureName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Thought byId(int id) {
        Thought[] all = values();
        return id >= 0 && id < all.length ? all[id] : NONE;
    }

    /** Fire within this many blocks shows the ALARM bubble (#73). */
    static final int ALARM_RADIUS = 8;
    private static final int NEED_PERIOD = 200;
    private static final int NEED_SHOWN = 60;
    private static final int HAPPY_PERIOD = 600;
    private static final int HAPPY_SHOWN = 60;

    /**
     * What the villager is thinking about right now. Problems blink (3 s of every 10 s) so a busy
     * street does not turn into a wall of icons; contentment shows briefly every 30 s.
     */
    static Thought pick(TownVillager villager, VillagerProfile p) {
        int phase = (villager.tickCount + villager.getId() * 37) % NEED_PERIOD;
        Thought problem = problem(villager, p);
        if (problem != NONE) {
            return phase < NEED_SHOWN ? problem : NONE;
        }
        if (villager.getActivity() == Activity.SLEEP && !villager.isSleeping()) return SLEEPY;
        int happyPhase = (villager.tickCount + villager.getId() * 53) % HAPPY_PERIOD;
        if (p.getHappiness() >= 80f && happyPhase < HAPPY_SHOWN) return HAPPY;
        return NONE;
    }

    private static Thought problem(TownVillager villager, VillagerProfile p) {
        var worldSim = HearthServices.worldSimOrStub();
        if (villager.level() instanceof net.minecraft.server.level.ServerLevel level
                && worldSim.isFireNear(level, villager.blockPosition(), ALARM_RADIUS)) return ALARM;
        if (worldSim.isSick(p.getVillagerId())) return SICK;
        if (p.getMoodModifiers().containsKey(EatGoal.HUNGRY)) return HUNGRY;
        for (NeedStatus need : p.getUnmetNeeds()) {
            switch (need.needId()) {
                case "food" -> {
                    return HUNGRY;
                }
                case "drink" -> {
                    return THIRSTY;
                }
                case "housing" -> {
                    return HOMELESS;
                }
                default -> {
                }
            }
        }
        if (p.getVillageId() == null) return NONE;
        var buildings = HearthServices.buildingsOrStub();
        if (buildings.getHome(p.getVillagerId()).isEmpty() && villager.getActivity() == Activity.SLEEP) return HOMELESS;
        ProfessionType job = p.getProfession();
        if (villager.getActivity() == Activity.WORK && job.workplace().isPresent()
                && buildings.getWorkplace(p.getVillagerId()).isEmpty()) {
            return ATTENTION; // has a job but nowhere to do it: build/sign the room
        }
        if (p.getHappiness() < 25f) return ATTENTION;
        return NONE;
    }
}
