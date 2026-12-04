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
public class StarterBlueprintsGameTests {
    private static final List<String> STARTER_PATHS = List.of(
            "blueprints/peasant_cottage",
            "blueprints/artisan_townhouse",
            "blueprints/stone_bakery",
            "blueprints/blacksmith_smithy",
            "blueprints/village_warehouse",
            "blueprints/farm_plot"
    );

    @GameTest(template = "test_field")
    public static void starterBlueprintNbtsBuildAndValidate(GameTestHelper helper) {
        BlueprintManager manager = new BlueprintManager();
        UUID vid = VillageSavedData.get(helper.getLevel())
                .createVillage("BlueprintBurg", helper.absolutePos(new BlockPos(2, 2, 2)), UUID.randomUUID())
                .villageId();

        for (String path : STARTER_PATHS) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, path);
            BlueprintManager.BlueprintDefinition def = manager.getCatalog().stream()
                    .filter(b -> b.id().equals(id))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Missing blueprint in catalog: " + id));

            BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
            List<BlueprintStructureLoader.BlockPlacement> placements =
                    BlueprintStructureLoader.resolvePlacements(helper.getLevel(), def, origin);
            helper.assertTrue(!placements.isEmpty(), "Empty placements for " + path);

            BlockPos signPos = null;
            for (BlueprintStructureLoader.BlockPlacement p : placements) {
                helper.getLevel().setBlock(p.worldPos(), p.state(), 2);
                if (p.state().getBlock() instanceof RoomSignBlock) {
                    signPos = p.worldPos();
                }
            }
            helper.assertTrue(signPos != null, "Blueprint missing RoomSignBlock: " + path);

            if (helper.getLevel().getBlockEntity(signPos) instanceof RoomSignBlockEntity signBe) {
                RoomScanner.ScanResult result = signBe.validateRoom(helper.getLevel(), vid);
                helper.assertTrue(result.isValid(),
                        "Blueprint " + path + " failed validation: " + result.missingRequirements());
            } else {
                helper.fail("Missing RoomSignBlockEntity at " + signPos + " for " + path);
            }

            // Clear placed blocks before next blueprint
            for (BlueprintStructureLoader.BlockPlacement p : placements) {
                helper.getLevel().removeBlock(p.worldPos(), false);
            }
        }
        helper.succeed();
    }
}
