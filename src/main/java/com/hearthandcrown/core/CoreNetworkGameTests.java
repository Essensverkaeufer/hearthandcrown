package com.hearthandcrown.core;

import com.hearthandcrown.core.net.VillageSnapshotPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CoreNetworkGameTests {

    @GameTest(template = "test_floor")
    public static void villageSnapshotSurvivesNetwork(GameTestHelper helper) {
        UUID vid = UUID.randomUUID();
        UUID hansId = UUID.randomUUID();
        UUID gretaId = UUID.randomUUID();
        VillageSnapshotPayload original = new VillageSnapshotPayload(
                true,
                vid,
                "Alderwick",
                2,
                88,
                42,
                "Raid incoming!",
                List.of(
                        new VillageSnapshotPayload.VillagerSummary(hansId, "Hans Miller", "BAKER", "ARTISAN", 91),
                        new VillageSnapshotPayload.VillagerSummary(gretaId, "Greta Shaw", "FARMER", "PEASANT", 85)
                        new VillageSnapshotPayload.VillagerSummary(
                                hansId, "Hans Miller", "BAKER", 4, "ARTISAN", 91,
                                List.of("HARDWORKING", "CHEERFUL"), "HOUSE_TIER_2", "BAKERY"),
                        new VillageSnapshotPayload.VillagerSummary(
                                gretaId, "Greta Shaw", "FARMER", 2, "PEASANT", 85,
                                List.of("GREEN_THUMB"), "HOUSE_TIER_1", "FARM")
                )
        );

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            VillageSnapshotPayload.CODEC.encode(buf, original);
            VillageSnapshotPayload decoded = VillageSnapshotPayload.CODEC.decode(buf);

            helper.assertTrue(decoded.inVillage(), "inVillage mismatch");
            helper.assertTrue(vid.equals(decoded.villageId()), "villageId mismatch");
            helper.assertTrue("Alderwick".equals(decoded.villageName()), "villageName mismatch");
            helper.assertTrue(decoded.population() == 2, "population mismatch");
            helper.assertTrue(decoded.happinessPercent() == 88, "happiness mismatch");
            helper.assertTrue(decoded.treasuryEmeralds() == 42, "treasury mismatch");
            helper.assertTrue("Raid incoming!".equals(decoded.activeAlert()), "alert mismatch");
            helper.assertTrue(decoded.roster().size() == 2, "roster size mismatch");
            var hans = decoded.roster().getFirst();
            helper.assertTrue(hansId.equals(hans.villagerId()), "villagerId mismatch");
            helper.assertTrue("Hans Miller".equals(hans.name()), "roster name mismatch");
            helper.assertTrue(hans.skillLevel() == 4, "skillLevel mismatch");
            helper.assertTrue(hans.traits().size() == 2 && "HARDWORKING".equals(hans.traits().getFirst()),
                    "traits round-trip mismatch");
            helper.assertTrue("HOUSE_TIER_2".equals(hans.homeRoom()), "homeRoom mismatch");
            helper.assertTrue("BAKERY".equals(hans.workplaceRoom()), "workplaceRoom mismatch");
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    /** A player whose client lacks our channel (vanilla client, mock player) must not crash the server. */
    @GameTest(template = "test_floor", batch = "network_guard")
    public static void snapshotSkipsPlayersWithoutChannel(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            com.hearthandcrown.core.net.VillageNetwork.sendSnapshot(player);
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
