package com.hearthandcrown.core;

import com.hearthandcrown.core.village.VillageProtectionHandler;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillageProtectionGameTests {

    @GameTest(template = "test_floor", batch = "village_protection")
    public static void nonMembersBlockedInsideRadiusUntilVisitorAccessEnabled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer officer = helper.makeMockServerPlayerInLevel();
        ServerPlayer member = helper.makeMockServerPlayerInLevel();
        ServerPlayer outsider = helper.makeMockServerPlayerInLevel();
        owner.setGameMode(GameType.SURVIVAL);
        officer.setGameMode(GameType.SURVIVAL);
        member.setGameMode(GameType.SURVIVAL);
        outsider.setGameMode(GameType.SURVIVAL);
        try {
            BlockPos center = helper.absolutePos(new BlockPos(2, 2, 2));
            VillageSavedData data = VillageSavedData.get(level);
            UUID vid = data.createVillage("Shieldton", center, owner.getUUID()).villageId();
            data.setRadius(vid, 32);
            data.addMember(vid, officer.getUUID());
            data.addMember(vid, member.getUUID());
            data.setOfficer(vid, owner.getUUID(), officer.getUUID(), true);

            BlockPos inside = center.offset(5, 0, 5);
            BlockPos outside = center.offset(100, 0, 100);

            // Default: protected from non-members inside radius
            helper.assertFalse(VillageProtectionHandler.canModifyOrOpen(level, outsider, inside),
                    "Non-member must be blocked inside village radius");
            helper.assertTrue(VillageProtectionHandler.canModifyOrOpen(level, owner, inside),
                    "Owner must be allowed inside village radius");
            helper.assertTrue(VillageProtectionHandler.canModifyOrOpen(level, officer, inside),
                    "Officer must be allowed inside village radius");
            helper.assertTrue(VillageProtectionHandler.canModifyOrOpen(level, member, inside),
                    "Member must be allowed inside village radius");
            helper.assertTrue(VillageProtectionHandler.canModifyOrOpen(level, outsider, outside),
                    "Non-member must be allowed outside village radius");

            // Regular member cannot toggle visitor access; officer can
            helper.assertFalse(data.setVisitorAccessAllowed(vid, member.getUUID(), true),
                    "Member must not be able to toggle visitor access");
            helper.assertTrue(data.setVisitorAccessAllowed(vid, officer.getUUID(), true),
                    "Officer must be able to enable visitor access");
            helper.assertTrue(VillageProtectionHandler.canModifyOrOpen(level, outsider, inside),
                    "Non-member should be allowed when visitor access is open");

            // NBT persistence check
            CompoundTag saved = data.save(new CompoundTag(), level.registryAccess());
            VillageSavedData reloaded = VillageSavedData.fromNbt(saved, level.registryAccess());
            helper.assertTrue(reloaded.isVisitorAccessAllowed(vid),
                    "Visitor access flag should persist across save/load");

            // Lock it back
            helper.assertTrue(data.setVisitorAccessAllowed(vid, owner.getUUID(), false),
                    "Owner must be able to lock visitor access");
            helper.assertFalse(VillageProtectionHandler.canModifyOrOpen(level, outsider, inside),
                    "Non-member must be blocked again after locking");

            // Atomic treasury + prestige reward helper
            helper.assertTrue(data.grantReward(vid, 15, 3), "grantReward should succeed");
            var snap = data.getVillage(vid).orElseThrow();
            helper.assertTrue(snap.treasuryEmeralds() == 15 && snap.prestige() == 3,
                    "Expected treasury=15, prestige=3 after grantReward");
        } finally {
            var list = level.getServer().getPlayerList();
            list.remove(owner);
            list.remove(officer);
            list.remove(member);
            list.remove(outsider);
        }
        helper.succeed();
    }
}
