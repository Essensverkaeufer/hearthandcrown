package com.hearthandcrown.core;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.VillageRole;
import com.hearthandcrown.building.net.BlueprintNetwork;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillageRolesGameTests {

    @GameTest(template = "test_floor")
    public static void rolePermissionsAndPromotionRoundTrip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        VillageSavedData data = VillageSavedData.get(level);

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer officer = helper.makeMockServerPlayerInLevel();
        ServerPlayer member = helper.makeMockServerPlayerInLevel();
        ServerPlayer outsider = helper.makeMockServerPlayerInLevel();

        UUID vid = data.createVillage("Roleville", new BlockPos(0, 64, 0), owner.getUUID()).villageId();
        data.addMember(vid, officer.getUUID());
        data.addMember(vid, member.getUUID());

        // Only owner can promote/demote
        helper.assertFalse(data.setOfficer(vid, member.getUUID(), officer.getUUID(), true),
                "Member should not be able to promote");
        helper.assertTrue(data.setOfficer(vid, owner.getUUID(), officer.getUUID(), true),
                "Owner should be able to promote member to officer");

        // IVillageService.getRole checks
        helper.assertTrue(HearthServices.villagesOrStub().getRole(level, owner, vid) == VillageRole.OWNER,
                "Owner should have OWNER role");
        helper.assertTrue(HearthServices.villagesOrStub().getRole(level, officer, vid) == VillageRole.OFFICER,
                "Promoted member should have OFFICER role");
        helper.assertTrue(HearthServices.villagesOrStub().getRole(level, member, vid) == VillageRole.MEMBER,
                "Regular member should have MEMBER role");
        helper.assertTrue(HearthServices.villagesOrStub().getRole(level, outsider, vid) == VillageRole.NONE,
                "Outsider should have NONE role");

        // Permissions: invite, accept join requests, place blueprints, spend treasury, deposit treasury
        for (UUID actor : new UUID[]{owner.getUUID(), officer.getUUID()}) {
            helper.assertTrue(data.canInvite(vid, actor), "Owner/Officer can invite");
            helper.assertTrue(data.canAcceptJoinRequests(vid, actor), "Owner/Officer can accept join requests");
            helper.assertTrue(data.canPlaceBlueprints(vid, actor), "Owner/Officer can place blueprints");
            helper.assertTrue(data.canSpendTreasury(vid, actor), "Owner/Officer can spend treasury");
            helper.assertTrue(data.canDepositTreasury(vid, actor), "Owner/Officer can deposit treasury");
        }
        helper.assertTrue(BlueprintNetwork.canPlaceBlueprint(level, owner, vid), "Owner can place blueprint");
        helper.assertTrue(BlueprintNetwork.canPlaceBlueprint(level, officer, vid), "Officer can place blueprint");

        // Member: deposit only
        helper.assertTrue(data.canDepositTreasury(vid, member.getUUID()), "Member can deposit treasury");
        helper.assertFalse(data.canInvite(vid, member.getUUID()), "Member cannot invite");
        helper.assertFalse(data.canAcceptJoinRequests(vid, member.getUUID()), "Member cannot accept join requests");
        helper.assertFalse(data.canPlaceBlueprints(vid, member.getUUID()), "Member cannot place blueprints");
        helper.assertFalse(BlueprintNetwork.canPlaceBlueprint(level, member, vid), "Member cannot place blueprint via network");
        helper.assertFalse(data.canSpendTreasury(vid, member.getUUID()), "Member cannot spend treasury");

        // Outsider: none
        helper.assertFalse(data.canDepositTreasury(vid, outsider.getUUID()), "Outsider cannot deposit");
        helper.assertFalse(BlueprintNetwork.canPlaceBlueprint(level, outsider, vid), "Outsider cannot place blueprint");

        // NBT save/load preserves OFFICER role
        CompoundTag saved = data.save(new CompoundTag(), level.registryAccess());
        VillageSavedData reloaded = VillageSavedData.fromNbt(saved, level.registryAccess());
        helper.assertTrue(reloaded.getRole(vid, officer.getUUID()) == VillageRole.OFFICER,
                "Officer role should survive NBT round-trip");

        // Demote back to member
        helper.assertTrue(data.setOfficer(vid, owner.getUUID(), officer.getUUID(), false),
                "Owner should be able to demote officer");
        helper.assertTrue(data.getRole(vid, officer.getUUID()) == VillageRole.MEMBER,
                "Demoted officer should become MEMBER");

        helper.succeed();
    }
}
