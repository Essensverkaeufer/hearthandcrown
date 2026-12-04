package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class RoomSignGameTests {

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void roomSignOutlineAndValiditySync(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 2));
        UUID vid = VillageSavedData.get(helper.getLevel()).createVillage("Signville", abs, UUID.randomUUID()).villageId();

        BlockPos signRel = new BlockPos(2, 2, 2);
        helper.setBlock(signRel, HearthAndCrownMod.ROOM_SIGNS.get(RoomType.GUARD_POST).get().defaultBlockState());

        if (helper.getBlockEntity(signRel) instanceof RoomSignBlockEntity signBe) {
            RoomScanner.ScanResult invalid = signBe.validateRoom(helper.getLevel(), vid);
            helper.assertTrue(!invalid.isValid(), "Should be invalid without lantern");
            helper.assertTrue(!signBe.isLastValid(), "lastValid should be false");

            helper.setBlock(new BlockPos(3, 2, 2), Blocks.LANTERN.defaultBlockState());
            RoomScanner.ScanResult valid = signBe.validateRoom(helper.getLevel(), vid);
            signBe.triggerOutline();
            helper.assertTrue(valid.isValid(), "Should be valid with lantern");
            helper.assertTrue(signBe.isLastValid(), "lastValid should be true");
            helper.assertTrue(signBe.getOutlineTicks() > 0, "outlineTicks should be > 0");
        } else {
            helper.fail("RoomSignBlockEntity missing");
        }
        helper.succeed();
    }
}
