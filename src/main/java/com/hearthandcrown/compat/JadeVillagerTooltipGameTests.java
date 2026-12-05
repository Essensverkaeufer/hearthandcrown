package com.hearthandcrown.compat;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.compat.jade.JadeVillagerData;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class JadeVillagerTooltipGameTests {

    @GameTest(template = "test_floor", batch = "jade_tooltip")
    public static void jadeServerDataIncludesMoodThoughtSicknessFamilyAndBond(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer viewer = helper.makeMockServerPlayerInLevel();
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
            UUID vid = VillageSavedData.get(level).createVillage("Jadetown", pos, viewer.getUUID()).villageId();

            UUID vId = HearthServices.villagerRegistryOrStub()
                    .spawnVillager(level, vid, pos, ProfessionType.BAKER)
                    .orElseThrow();
            UUID spouseId = HearthServices.villagerRegistryOrStub()
                    .spawnVillager(level, vid, pos.offset(1, 0, 0), ProfessionType.FARMER)
                    .orElseThrow();

            TownVillager tv = (TownVillager) level.getEntity(vId);
            helper.assertTrue(tv != null, "Expected spawned TownVillager");
            VillagerProfile profile = tv.profile().orElse(null);
            helper.assertTrue(profile != null, "Expected VillagerProfile");

            profile.setPartner(spouseId, true);
            profile.addChild(UUID.randomUUID());
            profile.addChild(UUID.randomUUID());
            profile.setBondEntry(viewer.getUUID(), new VillagerProfile.PlayerBondEntry(65, -1, -1)); // CLOSE_FRIEND
            tv.showThought(Thought.HUNGRY, 200);

            CompoundTag data = new CompoundTag();
            JadeVillagerData.appendServerData(data, tv, viewer);

            helper.assertTrue("hungry".equals(data.getString("Thought")),
                    "Expected Thought=hungry, got " + data.getString("Thought"));
            helper.assertTrue(data.contains("Spouse") && !data.getString("Spouse").isEmpty(),
                    "Expected Spouse name in Jade data");
            helper.assertTrue(data.getInt("ChildrenCount") == 2,
                    "Expected ChildrenCount=2, got " + data.getInt("ChildrenCount"));
            helper.assertTrue(data.getInt("PlayerBond") == 65,
                    "Expected PlayerBond=65, got " + data.getInt("PlayerBond"));
            helper.assertTrue("Close Friend".equals(data.getString("BondTier")),
                    "Expected BondTier=Close Friend, got " + data.getString("BondTier"));

            // Also verify SICK flag rendering
            data.putBoolean("Sick", true);
            List<String> lines = JadeVillagerData.buildTooltipLines(data).stream()
                    .map(Component::getString).toList();
            helper.assertTrue(lines.stream().anyMatch(s -> s.contains("Mood:")), "Missing Mood line: " + lines);
            helper.assertTrue(lines.stream().anyMatch(s -> s.contains("SICK")), "Missing SICK line: " + lines);
            helper.assertTrue(lines.stream().anyMatch(s -> s.contains("Thought: Hungry")), "Missing Thought line: " + lines);
            helper.assertTrue(lines.stream().anyMatch(s -> s.contains("Family:") && s.contains("2 children")),
                    "Missing Family line: " + lines);
            helper.assertTrue(lines.stream().anyMatch(s -> s.contains("Bond: Close Friend (65)")),
                    "Missing Bond line: " + lines);

            tv.discard();
            if (level.getEntity(spouseId) != null) {
                level.getEntity(spouseId).discard();
            }
        } finally {
            level.getServer().getPlayerList().remove(viewer);
        }
        helper.succeed();
    }
}
