package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.villager.profile.TraitInfo;

import java.util.List;

/**
 * The 24-hour routine. Default day: 06 wake & breakfast, 07-17 work, 17-21 socialize, 21-06 sleep.
 * Early Birds run 2h earlier, Night Owls 2h later; Workaholics work 2h longer, Lazy villagers 2h less
 * (taken from / given to the evening).
 */
public final class DailySchedule {

    public static final int WAKE_HOUR = 6;
    public static final int WORK_START = 7;
    public static final int WORK_END = 17;
    public static final int SLEEP_HOUR = 21;

    private DailySchedule() {
    }

    /** Hour of day 0-23 for a level day time (tick 0 = 06:00). */
    public static int hourOf(long dayTime) {
        return (int) ((Math.floorMod(dayTime, 24000L) / 1000L + 6) % 24);
    }

    public static Activity at(List<Trait> traits, long dayTime) {
        int shift = 0;
        int extraWork = 0;
        for (Trait t : traits) {
            shift += TraitInfo.scheduleShiftHours(t);
            extraWork += TraitInfo.extraWorkHours(t);
        }
        int hour = Math.floorMod(hourOf(dayTime) - shift, 24);
        int workEnd = Math.max(WORK_START + 4, Math.min(SLEEP_HOUR - 1, WORK_END + extraWork));
        if (hour >= SLEEP_HOUR || hour < WAKE_HOUR) return Activity.SLEEP;
        if (hour < WORK_START) return Activity.WAKE;
        if (hour < workEnd) return Activity.WORK;
        return Activity.SOCIAL;
    }
}
