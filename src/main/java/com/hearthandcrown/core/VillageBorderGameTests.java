package com.hearthandcrown.core;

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
public class VillageBorderGameTests {

    @GameTest(template = "test_floor")
    public static void snapshotCarriesBorderCenterAndRadius(GameTestHelper helper) {
        BlockPos center = new BlockPos(100, 64, -200);
        VillageSnapshotPayload payload = new VillageSnapshotPayload(
                true, UUID.randomUUID(), "Oakhaven", center, 160, 4, 82, 30, "", List.of());

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            VillageSnapshotPayload.CODEC.encode(buf, payload);
            VillageSnapshotPayload decoded = VillageSnapshotPayload.CODEC.decode(buf);
            helper.assertTrue(center.equals(decoded.centerPos()), "centerPos mismatch");
            helper.assertTrue(decoded.radius() == 160, "radius mismatch");
        } finally {
            buf.release();
        }
        helper.succeed();
    }
}
