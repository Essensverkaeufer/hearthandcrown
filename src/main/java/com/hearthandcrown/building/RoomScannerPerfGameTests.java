package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class RoomScannerPerfGameTests {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoomScannerPerfGameTests.class);

    @GameTest(template = "test_field")
    public static void placedBedTriggersRoomRevalidation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            // Build enclosed 5x5x4 stone room with oak door, torch, and room sign (missing bed)
            for (int x = 1; x <= 5; x++) {
                for (int z = 1; z <= 5; z++) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE_BRICKS);
                    helper.setBlock(new BlockPos(x, 5, z), Blocks.OAK_PLANKS);
                    boolean wall = x == 1 || x == 5 || z == 1 || z == 5;
                    for (int y = 2; y <= 4; y++) {
                        helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE_BRICKS : Blocks.AIR);
                    }
                }
            }
            helper.setBlock(new BlockPos(3, 2, 1), Blocks.OAK_DOOR);
            helper.setBlock(new BlockPos(3, 3, 1), Blocks.AIR);
            helper.setBlock(new BlockPos(2, 2, 2), Blocks.TORCH);
            helper.setBlock(new BlockPos(4, 2, 4),
                    HearthAndCrownMod.ROOM_SIGNS.get(RoomType.HOUSE_TIER_1).get().defaultBlockState());

            UUID vid = VillageSavedData.get(level)
                    .createVillage("Perfville", helper.absolutePos(new BlockPos(3, 2, 3)), player.getUUID())
                    .villageId();

            RoomSignBlockEntity sign = helper.getBlockEntity(new BlockPos(4, 2, 4));
            sign.validateRoom(level, vid);
            sign.serverTick(level); // registers in ACTIVE_SIGNS and clears initial dirty flag
            helper.assertFalse(sign.isLastValid(), "House without bed must initially be invalid");

            // Place a bed inside the room and fire EntityPlaceEvent
            BlockPos bedRel = new BlockPos(2, 2, 4);
            helper.setBlock(bedRel, Blocks.RED_BED);
            BlockPos bedAbs = helper.absolutePos(bedRel);
            NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(
                    BlockSnapshot.create(level.dimension(), level, bedAbs),
                    Blocks.AIR.defaultBlockState(),
                    player));

            // Next tick should immediately revalidate without waiting 3600 ticks
            sign.serverTick(level);
            helper.assertTrue(sign.isLastValid(), "Placing bed must trigger immediate revalidation to valid");

            // Benchmark 3 villages x 15 rooms (45 signs) over 200 steady-state ticks
            List<RoomSignBlockEntity> signs = new ArrayList<>(45);
            for (int i = 0; i < 45; i++) {
                RoomSignBlockEntity s = new RoomSignBlockEntity(
                        helper.absolutePos(new BlockPos(4, 2, 4)),
                        sign.getBlockState(),
                        RoomType.HOUSE_TIER_1);
                s.validateRoom(level, vid);
                s.serverTick(level);
                signs.add(s);
            }
            long startNs = System.nanoTime();
            for (int t = 0; t < 200; t++) {
                for (RoomSignBlockEntity s : signs) {
                    s.serverTick(level);
                }
            }
            double totalMs = (System.nanoTime() - startNs) / 1_000_000.0;
            double msPerTick = totalMs / 200.0;
            LOGGER.info("RoomScanner steady-state (45 rooms x 200 ticks): {} ms total, {} ms/tick",
                    String.format("%.3f", totalMs), String.format("%.4f", msPerTick));
            helper.assertTrue(msPerTick < 1.0, "Steady-state 45 rooms must take < 1 ms/tick");
            for (RoomSignBlockEntity s : signs) {
                s.setRemoved();
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
