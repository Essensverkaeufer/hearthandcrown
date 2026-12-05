package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.net.VillageNetwork;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class StormGameTests {
    private StormGameTests() {}

    @GameTest(template = "test_floor", batch = "village_storm_weather")
    public static void sustainedStormAlertsAndSlowsOnlyExposedVillageFarms(GameTestHelper helper) {
        var level = helper.getLevel();
        var farm = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                helper.absolutePos(new BlockPos(2, 2, 2)));
        var village = VillageSavedData.get(level).createVillage("Storm test", farm, UUID.randomUUID()).villageId();
        var buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        UUID room = UUID.randomUUID();
        buildings.registerOrUpdate(new RoomInstance(room, village, RoomType.FARM, farm, farm, farm, 1, 1, true));

        float rain = level.getRainLevel(1);
        float thunder = level.getThunderLevel(1);
        long start = level.getGameTime();
        try {
            level.setRainLevel(1);
            level.setThunderLevel(1);
            VillageStorms.sample(level, start, true);
            helper.assertTrue(!VillageStorms.slowsFarmGrowth(level, farm), "a brief storm slowed crops");
            long severe = start + VillageStorms.SEVERE_AFTER_TICKS;
            VillageStorms.sample(level, severe, true);
            helper.assertTrue(!VillageNetwork.getActiveAlert(village, severe).isEmpty(), "storm did not alert village");
            helper.assertTrue(VillageStorms.slowsFarmGrowth(level, farm), "exposed farm was unaffected at " + farm
                    + ", rain=" + level.isRainingAt(farm.above()) + ", flooded=" + StormLedger.get(level).flooded);
            helper.assertTrue(!VillageStorms.slowsFarmGrowth(level, farm.offset(3, 0, 0)),
                    "flood slowed an unregistered crop");
            VillageStorms.sample(level, severe + 20, false);
            helper.assertTrue(VillageNetwork.getActiveAlert(village, severe + 20).isEmpty(), "stale storm alert");
            helper.assertTrue(!VillageStorms.slowsFarmGrowth(level, farm), "flood penalty persisted after storm");
            helper.succeed();
        } finally {
            VillageStorms.sample(level, start + VillageStorms.SEVERE_AFTER_TICKS + 20, false);
            level.setRainLevel(rain);
            level.setThunderLevel(thunder);
            buildings.remove(village, room);
        }
    }
}
