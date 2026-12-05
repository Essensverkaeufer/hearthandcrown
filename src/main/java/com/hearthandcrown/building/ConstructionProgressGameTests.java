package com.hearthandcrown.building;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ConstructionProgressGameTests {

    @GameTest(template = "test_field")
    public static void constructionProgressUpdatesAtHalfBuiltAndCanCancel(GameTestHelper helper) {
        BlueprintManager.BlueprintDefinition cottage = new BlueprintManager().getCatalog().stream()
                .filter(b -> b.id().equals(ResourceLocation.fromNamespaceAndPath(
                        HearthAndCrownMod.MOD_ID, "blueprints/peasant_cottage")))
                .findFirst()
                .orElseThrow();

        BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
        UUID vid = VillageSavedData.get(helper.getLevel())
                .createVillage("Buildburg", origin, UUID.randomUUID())
                .villageId();

        BlueprintWorkTaskSource source = new BlueprintWorkTaskSource();
        UUID siteId = source.enqueueSite(helper.getLevel(), vid, cottage, origin, 0);

        List<BlueprintWorkTaskSource.SiteProgress> initial = source.getActiveSites(helper.getLevel(), vid);
        helper.assertTrue(initial.size() == 1, "Expected 1 active construction site");
        helper.assertTrue(initial.getFirst().percent() == 0, "Initial progress must be 0%");

        // Place half of the resolved blocks in the world
        List<BlueprintStructureLoader.BlockPlacement> placements =
                BlueprintStructureLoader.resolvePlacements(helper.getLevel(), cottage, origin, 0);
        int half = placements.size() / 2;
        for (int i = 0; i < half; i++) {
            var p = placements.get(i);
            helper.getLevel().setBlock(p.worldPos(), p.state(), 2);
        }

        List<BlueprintWorkTaskSource.SiteProgress> mid = source.getActiveSites(helper.getLevel(), vid);
        helper.assertTrue(mid.size() == 1, "Site should still be active at 50%");
        int pct = mid.getFirst().percent();
        helper.assertTrue(pct >= 45 && pct <= 55, "Expected ~50% progress, got " + pct + "%");

        // Cancel removes site
        helper.assertTrue(source.cancelSite(vid, siteId), "cancelSite should succeed");
        helper.assertTrue(source.getActiveSites(helper.getLevel(), vid).isEmpty(),
                "Active sites should be empty after cancel");

        for (int i = 0; i < half; i++) {
            helper.getLevel().removeBlock(placements.get(i).worldPos(), false);
        }
        helper.succeed();
    }
}
