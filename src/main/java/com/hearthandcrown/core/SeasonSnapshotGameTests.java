package com.hearthandcrown.core;

import com.hearthandcrown.core.net.VillageSnapshotPayload;
import com.hearthandcrown.worldsim.VillageSeasons;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class SeasonSnapshotGameTests {

    @GameTest(template = "test_floor")
    public static void seasonSyncsInVillageSnapshotPayload(GameTestHelper helper) {
        String liveSeason = VillageSeasons.current(helper.getLevel()).name();
        helper.assertTrue(liveSeason.equals("SPRING") || liveSeason.equals("SUMMER")
                        || liveSeason.equals("AUTUMN") || liveSeason.equals("WINTER"),
                "Unexpected live season name: " + liveSeason);

        VillageSnapshotPayload in = new VillageSnapshotPayload(
                true, UUID.randomUUID(), "Seasonville", new BlockPos(0, 64, 0), 128,
                4, 82, 40, "", List.of(), List.of(),
                VillageSnapshotPayload.EconomySummary.EMPTY, List.of(), ItemStack.EMPTY,
                List.of(), List.of(), List.of(), List.of(), "WINTER");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            VillageSnapshotPayload.CODEC.encode(buf, in);
            VillageSnapshotPayload out = VillageSnapshotPayload.CODEC.decode(buf);
            helper.assertTrue("WINTER".equals(out.season()),
                    "Expected WINTER after round-trip, got " + out.season());
        } finally {
            buf.release();
        }
        helper.succeed();
    }
}
