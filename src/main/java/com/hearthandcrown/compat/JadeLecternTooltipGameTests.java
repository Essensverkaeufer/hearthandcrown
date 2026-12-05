package com.hearthandcrown.compat;

import com.hearthandcrown.compat.jade.JadeLecternData;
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

/**
 * Verifies Jade Town Hall Lectern tooltip server data and tooltip formatting (#303).
 */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JadeLecternTooltipGameTests {

    private JadeLecternTooltipGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void lecternTooltipShowsUnfoundedAndFoundedVillageStats(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lecternPos = helper.absolutePos(new BlockPos(2, 2, 2));

        // Non-lectern block yields empty NBT
        CompoundTag stoneTag = new CompoundTag();
        JadeLecternData.appendServerData(stoneTag, level, lecternPos, Blocks.STONE);
        helper.assertTrue(stoneTag.isEmpty(), "Non-lectern block should not produce lectern Jade data");

        // Unfounded lectern far from any village
        BlockPos remotePos = lecternPos.offset(10_000, 0, 10_000);
        CompoundTag unfoundedTag = new CompoundTag();
        JadeLecternData.appendServerData(unfoundedTag, level, remotePos, HearthAndCrownMod.TOWN_HALL_LECTERN.get());
        helper.assertTrue(unfoundedTag.getBoolean("LecternUnfounded"),
                "Lectern far from villages should flag LecternUnfounded");
        List<Component> unfoundedLines = JadeLecternData.buildTooltipLines(unfoundedTag);
        helper.assertTrue(unfoundedLines.size() == 1,
                "Expected 1 hint line for unfounded lectern, got " + unfoundedLines.size());

        // Founded village with treasury, prestige, and toggled visitor access
        UUID ownerId = UUID.randomUUID();
        VillageSavedData saved = VillageSavedData.get(level);
        var village = saved.createVillage("Crownhaven", lecternPos, ownerId);
        saved.depositEmeralds(village.villageId(), 42);
        saved.addPrestige(village.villageId(), 15);

        CompoundTag closedTag = new CompoundTag();
        JadeLecternData.appendServerData(closedTag, level, lecternPos, HearthAndCrownMod.TOWN_HALL_LECTERN.get());
        helper.assertTrue("Crownhaven".equals(closedTag.getString("LecternVillageName")),
                "Expected village name Crownhaven, got " + closedTag.getString("LecternVillageName"));
        helper.assertTrue(closedTag.getInt("LecternTreasury") == 42,
                "Expected 42 emeralds in treasury, got " + closedTag.getInt("LecternTreasury"));
        helper.assertTrue(closedTag.getInt("LecternPrestige") == 15,
                "Expected 15 prestige, got " + closedTag.getInt("LecternPrestige"));
        helper.assertTrue(!closedTag.getBoolean("LecternVisitorAccess"),
                "Visitor access should default to false");
        helper.assertTrue(!closedTag.getString("LecternSeason").isBlank(),
                "Season key should be populated");
        List<Component> closedLines = JadeLecternData.buildTooltipLines(closedTag);
        helper.assertTrue(closedLines.size() == 3,
                "Expected 3 tooltip lines for founded lectern, got " + closedLines.size());

        // Toggle visitor access on and verify tooltip reflects it
        saved.setVisitorAccessAllowed(village.villageId(), ownerId, true);
        CompoundTag openTag = new CompoundTag();
        JadeLecternData.appendServerData(openTag, level, lecternPos, HearthAndCrownMod.TOWN_HALL_LECTERN.get());
        helper.assertTrue(openTag.getBoolean("LecternVisitorAccess"),
                "Visitor access should now be true");
        List<Component> openLines = JadeLecternData.buildTooltipLines(openTag);
        helper.assertTrue(openLines.size() == 3 && !openLines.get(2).equals(closedLines.get(2)),
                "Visitor access line should change when toggled");

        helper.succeed();
    }
}
