package com.hearthandcrown.villager.test;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.villager.social.Festivals;
import com.hearthandcrown.villager.social.SocialGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Weddings and births start a village festival (#251). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FestivalGameTests {

    private FestivalGameTests() {
    }

    private static float festive(VillagerProfile p) {
        var m = p.getMoodModifiers().get(Festivals.FESTIVE);
        return m == null ? 0f : m.delta();
    }

    @GameTest(template = "test_floor")
    public static void weddingStartsAFestivalAndCheersTheVillage(GameTestHelper helper) {
        TownVillager bride = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 1);
        TownVillager groom = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 1);
        TownVillager guest = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 3);
        TownVillager stranger = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 3);
        helper.runAfterDelay(2, () -> {
            var level = helper.getLevel();
            UUID village = VillageSavedData.get(level).createVillage("Merryvale", helper.absolutePos(new BlockPos(2, 2, 2)),
                    UUID.randomUUID()).villageId();
            VillagerProfile pa = bride.profile().orElseThrow();
            VillagerProfile pb = groom.profile().orElseThrow();
            VillagerProfile pg = guest.profile().orElseThrow();
            for (VillagerProfile p : List.of(pa, pb, pg)) {
                p.setTraits(List.of());
                p.setVillageId(village);
            }
            VillagerProfile ps = stranger.profile().orElseThrow();
            ps.setVillageId(null);
            helper.assertTrue(Festivals.active(level, village).isEmpty(), "festival before the wedding");
            float before = pg.getHappiness();

            SocialGraph.marry(level, pa, pb);

            var festival = Festivals.active(level, village).orElse(null);
            helper.assertTrue(festival != null, "the wedding did not start a festival");
            helper.assertTrue(festival.reason() == Festivals.Reason.WEDDING, "wrong reason " + festival.reason());
            helper.assertTrue(festival.endsAt() == level.getGameTime() + Festivals.DURATION_TICKS, "wrong length");
            helper.assertTrue(festive(pg) == Festivals.CHEER_MOOD, "guest got no festive mood: " + pg.getMoodModifiers());
            helper.assertTrue(pg.getHappiness() > before, "guest mood did not rise: " + before + " -> " + pg.getHappiness());
            helper.assertTrue(festive(ps) == 0f, "a villager from outside the village joined the cheering");
            helper.succeed();
        });
    }

    /** Own batch: moves the clock to the evening. */
    @GameTest(template = "test_field", batch = "festival", timeoutTicks = 400)
    public static void villagersGatherAndCelebrateInTheEvening(GameTestHelper helper) {
        var level = helper.getLevel();
        level.setDayTime(12000); // 18:00
        TownVillager mother = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 13, 2, 5);
        TownVillager guest = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 1);
        UUID village = VillageSavedData.get(level).createVillage("Merryvale", helper.absolutePos(new BlockPos(12, 2, 4)),
                UUID.randomUUID()).villageId();
        helper.runAfterDelay(2, () -> {
            VillagerProfile pm = mother.profile().orElseThrow();
            VillagerProfile pg = guest.profile().orElseThrow();
            for (VillagerProfile p : List.of(pm, pg)) {
                p.setTraits(List.of());
                p.setVillageId(village);
            }
            helper.assertTrue(Festivals.start(level, village, Festivals.Reason.BIRTH, pm, "Pip").isPresent(),
                    "festival did not start");
        });
        helper.succeedWhen(() -> {
            level.setDayTime(12000);
            VillagerProfile pg = guest.profile().orElse(null);
            helper.assertTrue(pg != null, "no profile");
            BlockPos spot = helper.absolutePos(new BlockPos(12, 2, 4));
            double dist = Math.sqrt(guest.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5));
            helper.assertTrue(festive(pg) == Festivals.ATTEND_MOOD, "guest not celebrating yet (distance " + dist
                    + ", festive " + festive(pg) + ", activity " + guest.getActivity() + ", goals " + guest.goalSelectorRunning() + ")");
            helper.assertTrue(dist <= 6.0, "celebrating far from the festival: " + dist);
        });
    }
}
