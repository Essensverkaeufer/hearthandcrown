package com.hearthandcrown.core;

import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.RoomScanner;
import com.hearthandcrown.client.RtsRoomOutlineRenderer;
import com.hearthandcrown.client.VillageBorderRenderer;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ClientPerfCapGameTests {

    @GameTest(template = "test_floor")
    public static void capsParticlesAndCullsOutOfRangeVillages(GameTestHelper helper) {
        // 5 villages x 15 rooms = 75 rooms; only village 0 is within 128m render distance
        List<VillageSnapshotPayload.RoomSummary> allRooms = new ArrayList<>(75);
        for (int v = 0; v < 5; v++) {
            int baseX = v * 400;
            for (int r = 0; r < 15; r++) {
                BlockPos min = new BlockPos(baseX + r * 8, 64, 0);
                BlockPos max = min.offset(5, 4, 5);
                allRooms.add(new VillageSnapshotPayload.RoomSummary("HOUSE_TIER_1", min, max, true));
            }
        }

        long t0 = System.nanoTime();
        List<VillageSnapshotPayload.RoomSummary> visible = RtsRoomOutlineRenderer.filterVisibleRooms(
                allRooms, 0.0, 65.0, 0.0, 128.0, RtsRoomOutlineRenderer.MAX_OUTLINES_PER_FRAME);
        long elapsedNs = System.nanoTime() - t0;
        HearthAndCrownMod.LOGGER.info("ClientPerfCapGameTests: 5 villages x 15 rooms filter time = {} ms ({} visible)",
                String.format("%.4f", elapsedNs / 1_000_000.0), visible.size());

        helper.assertTrue(visible.size() == 15,
                "Expected only the 15 rooms in the nearby village, got " + visible.size());

        // Border particle cap & distance cull
        var nearBorder = VillageBorderRenderer.computeVisibleBorderPoints(
                new BlockPos(0, 64, 0), 64, 60.0, 0.0, 96.0, VillageBorderRenderer.MAX_PARTICLES_PER_TICK);
        helper.assertTrue(!nearBorder.isEmpty() && nearBorder.size() <= VillageBorderRenderer.MAX_PARTICLES_PER_TICK,
                "Border particles must be capped at " + VillageBorderRenderer.MAX_PARTICLES_PER_TICK);

        var farBorder = VillageBorderRenderer.computeVisibleBorderPoints(
                new BlockPos(1000, 64, 1000), 64, 0.0, 0.0, 96.0, VillageBorderRenderer.MAX_PARTICLES_PER_TICK);
        helper.assertTrue(farBorder.isEmpty(), "Far village border must be culled");

        // Room sign outline particle cap
        RoomInstance hugeRoom = new RoomInstance(
                UUID.randomUUID(), UUID.randomUUID(), RoomType.FARM,
                BlockPos.ZERO, new BlockPos(0, 64, 0), new BlockPos(40, 68, 40), 1, 1, true);
        int capped = RoomScanner.countCappedOutlineParticles(hugeRoom, RoomScanner.MAX_OUTLINE_PARTICLES);
        helper.assertTrue(capped <= RoomScanner.MAX_OUTLINE_PARTICLES,
                "Room outline particles must be capped at " + RoomScanner.MAX_OUTLINE_PARTICLES);

        helper.succeed();
    }
}
