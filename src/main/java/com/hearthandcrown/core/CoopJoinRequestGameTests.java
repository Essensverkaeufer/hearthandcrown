package com.hearthandcrown.core;

import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CoopJoinRequestGameTests {

    @GameTest(template = "test_floor")
    public static void joinRequestAcceptAndExpiryFlow(GameTestHelper helper) {
        VillageSavedData data = VillageSavedData.get(helper.getLevel());
        UUID owner = UUID.randomUUID();
        UUID requester = UUID.randomUUID();
        UUID deniedPlayer = UUID.randomUUID();
        UUID villageId = data.createVillage("Coopstead", new BlockPos(0, 64, 0), owner).villageId();

        long t0 = 1000L;
        helper.assertTrue(data.requestJoin(villageId, requester, "Alice", t0), "First join request should succeed");
        helper.assertFalse(data.requestJoin(villageId, requester, "Alice", t0 + 10),
                "Duplicate pending join request should be rejected");
        helper.assertFalse(data.getVillage(villageId).orElseThrow().memberPlayerIds().contains(requester),
                "Requester must not be a member before acceptance");
        helper.assertTrue(data.getPendingRequests(villageId, t0 + 10).size() == 1,
                "Pending requests should contain 1 entry");

        // Expiry after 1 Minecraft day (24000 ticks)
        helper.assertTrue(data.getPendingRequests(villageId, t0 + VillageSavedData.JOIN_REQUEST_TTL_TICKS + 1).isEmpty(),
                "Expired request must be pruned after 1 day");
        helper.assertFalse(data.acceptJoinRequest(villageId, requester, t0 + VillageSavedData.JOIN_REQUEST_TTL_TICKS + 1),
                "Accepting an expired request must fail");

        // Fresh request -> accept -> becomes member
        long t1 = t0 + VillageSavedData.JOIN_REQUEST_TTL_TICKS + 100;
        helper.assertTrue(data.requestJoin(villageId, requester, "Alice", t1), "Fresh join request should succeed");
        helper.assertTrue(data.acceptJoinRequest(villageId, requester, t1 + 5), "Accepting request should succeed");
        helper.assertTrue(data.getVillage(villageId).orElseThrow().memberPlayerIds().contains(requester),
                "Accepted requester must become a member");
        helper.assertTrue(data.getPendingRequests(villageId, t1 + 5).isEmpty(),
                "Accepted request must be cleared from pending list");

        // Deny request does not add member
        helper.assertTrue(data.requestJoin(villageId, deniedPlayer, "Bob", t1 + 10), "Second request should succeed");
        helper.assertTrue(data.denyJoinRequest(villageId, deniedPlayer), "Denying request should succeed");
        helper.assertFalse(data.getVillage(villageId).orElseThrow().memberPlayerIds().contains(deniedPlayer),
                "Denied requester must not become a member");

        helper.succeed();
    }
}
