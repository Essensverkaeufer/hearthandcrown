package com.hearthandcrown.core;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.client.VillagerNameplateFormat;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillagerNameplateGameTests {

    @GameTest(template = "test_floor")
    public static void nameplateFormattingMoodColorAndDistanceRules(GameTestHelper helper) {
        // Visibility rules: within 8 blocks and not sneaking
        helper.assertTrue(VillagerNameplateFormat.shouldShowNameplate(49.0, false),
                "7 blocks away and not sneaking should show nameplate");
        helper.assertTrue(VillagerNameplateFormat.shouldShowNameplate(64.0, false),
                "Exactly 8 blocks away and not sneaking should show nameplate");
        helper.assertFalse(VillagerNameplateFormat.shouldShowNameplate(64.1, false),
                "Beyond 8 blocks should hide nameplate");
        helper.assertFalse(VillagerNameplateFormat.shouldShowNameplate(4.0, true),
                "Sneaking player should hide nameplate");

        // Mood color thresholds
        helper.assertTrue(VillagerNameplateFormat.moodColor(70) == ChatFormatting.GREEN, "70+ must be GREEN");
        helper.assertTrue(VillagerNameplateFormat.moodColor(95) == ChatFormatting.GREEN, "95 must be GREEN");
        helper.assertTrue(VillagerNameplateFormat.moodColor(69) == ChatFormatting.GOLD, "69 must be GOLD");
        helper.assertTrue(VillagerNameplateFormat.moodColor(40) == ChatFormatting.GOLD, "40 must be GOLD");
        helper.assertTrue(VillagerNameplateFormat.moodColor(39) == ChatFormatting.RED, "<40 must be RED");

        // Roster mood lookup & formatting
        UUID vid = UUID.randomUUID();
        var roster = List.of(new VillageSnapshotPayload.VillagerSummary(
                vid, "Ada Baker", "BAKER", 3, "ARTISAN", 35, List.of(), "House", "Bakery"));
        int mood = VillagerNameplateFormat.resolveMood(vid, roster);
        helper.assertTrue(mood == 35, "Expected mood 35 from roster, got " + mood);

        Component plate = VillagerNameplateFormat.formatNameplate("Ada Baker", ProfessionType.BAKER, mood);
        String text = plate.getString();
        helper.assertTrue(text.contains("Ada Baker") && text.startsWith(VillagerNameplateFormat.professionIcon(ProfessionType.BAKER)),
                "Expected profession icon prefix and villager name, got: " + text);
        helper.assertTrue(plate.getSiblings().size() == 1
                        && plate.getSiblings().get(0).getStyle().getColor() != null
                        && plate.getSiblings().get(0).getStyle().getColor().getValue() == ChatFormatting.RED.getColor(),
                "Expected red color on low-mood villager name");

        // Every profession has a non-empty icon
        for (ProfessionType p : ProfessionType.values()) {
            helper.assertTrue(!VillagerNameplateFormat.professionIcon(p).isBlank(),
                    "Missing icon for profession " + p);
        }

        helper.succeed();
    }
}
