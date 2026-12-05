package com.hearthandcrown.compat;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.compat.jade.JadeRoomData;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class JadeRoomTooltipGameTests {

    @GameTest(template = "test_floor")
    public static void jadeRoomSignDataShowsValidityOccupantsAndNextTierHint(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos max = min.offset(2, 2, 2);
        BlockPos signPos = min.offset(1, 0, 1);

        UUID vid = VillageSavedData.get(level).createVillage("JadeRoomTown", signPos, UUID.randomUUID()).villageId();
        UUID roomId = UUID.randomUUID();
        UUID residentId = UUID.randomUUID();

        level.setBlock(min, Blocks.RED_BED.defaultBlockState(), 3);
        RoomInstance house = new RoomInstance(roomId, vid, RoomType.HOUSE_TIER_1, signPos, min, max, 1, 2, true);
        BuildingRegistryImpl buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        buildings.registerOrUpdate(house);
        try {
            buildings.claimBedInRoom(vid, residentId, roomId);

            CompoundTag data = new CompoundTag();
            JadeRoomData.appendServerData(data, level, signPos,
                    HearthAndCrownMod.ROOM_SIGNS.get(RoomType.HOUSE_TIER_1).get());

            helper.assertTrue(data.getBoolean("Valid"), "Expected Valid=true");
            helper.assertTrue(data.getInt("Occupants") == 1,
                    "Expected Occupants=1, got " + data.getInt("Occupants"));
            helper.assertTrue(data.getInt("Capacity") == 2, "Expected Capacity=2");
            helper.assertTrue(data.contains("NextTierHint") && data.getString("NextTierHint").startsWith("For Tier 2:"),
                    "Expected NextTierHint for Tier 2, got " + data.getString("NextTierHint"));

            List<String> lines = JadeRoomData.buildTooltipLines(data).stream()
                    .map(Component::getString).toList();
            helper.assertTrue(lines.stream().anyMatch(s -> s.contains("HOUSE_TIER_1 (Valid)")), "Missing header: " + lines);
            helper.assertTrue(lines.stream().anyMatch(s -> s.contains("Occupants: 1/2")), "Missing occupants: " + lines);
            helper.assertTrue(lines.stream().anyMatch(s -> s.startsWith("For Tier 2:")), "Missing next tier hint: " + lines);
        } finally {
            buildings.releaseClaims(residentId);
            buildings.remove(vid, roomId);
        }
        helper.succeed();
    }
}
