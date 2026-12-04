package com.hearthandcrown.core;

import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class RtsRoomOutlineGameTests {

    @GameTest(template = "test_floor")
    public static void roomSummariesSurviveSnapshotAndIncludeInvalidRooms(GameTestHelper helper) {
        UUID vid = UUID.randomUUID();
        UUID r1 = UUID.randomUUID();
        UUID r2 = UUID.randomUUID();
        BuildingRegistryImpl reg = new BuildingRegistryImpl();
        reg.registerOrUpdate(new RoomInstance(
                r1, vid, RoomType.HOUSE_TIER_1, new BlockPos(0, 64, 0),
                new BlockPos(-2, 64, -2), new BlockPos(2, 67, 2), 10, 2, true));
        reg.registerOrUpdate(new RoomInstance(
                r2, vid, RoomType.BAKERY, new BlockPos(10, 64, 0),
                new BlockPos(8, 64, -2), new BlockPos(12, 67, 2), 0, 1, false));

        List<RoomInstance> all = reg.getAllRooms(vid);
        helper.assertTrue(all.size() == 2, "getAllRooms must include both valid and invalid rooms");

        List<VillageSnapshotPayload.RoomSummary> summaries = all.stream()
                .map(r -> new VillageSnapshotPayload.RoomSummary(
                        r.type().name(), r.minCorner(), r.maxCorner(), r.valid()))
                .toList();

        VillageSnapshotPayload payload = new VillageSnapshotPayload(
                true, vid, "Outlineburg", new BlockPos(0, 64, 0), 128, 0, 75, 0, "", List.of(), summaries);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            VillageSnapshotPayload.CODEC.encode(buf, payload);
            VillageSnapshotPayload decoded = VillageSnapshotPayload.CODEC.decode(buf);
            helper.assertTrue(decoded.rooms().size() == 2, "RoomSummary list must survive network codec");
            helper.assertTrue(decoded.rooms().stream().anyMatch(r -> !r.valid() && "BAKERY".equals(r.roomType())),
                    "Invalid bakery room summary must survive network codec");
        } finally {
            buf.release();
        }
        helper.succeed();
    }
}
