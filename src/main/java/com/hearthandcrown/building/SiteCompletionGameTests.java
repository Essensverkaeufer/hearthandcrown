package com.hearthandcrown.building;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Finished construction sites register their room (#227). Own batch: buildings overflow the field. */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SiteCompletionGameTests {

    private SiteCompletionGameTests() {
    }

    @GameTest(template = "test_field", batch = "blueprints")
    public static void finishedSiteRegistersItsRoom(GameTestHelper helper) {
        var level = helper.getLevel();
        UUID village = VillageSavedData.get(level).createVillage("Builderton", helper.absolutePos(new BlockPos(2, 2, 2)),
                UUID.randomUUID()).villageId();
        var def = new BlueprintManager().getCatalog().stream().filter(d -> d.id().getPath().endsWith("peasant_cottage"))
                .findFirst().orElseThrow();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
        var tasks = HearthAndCrownMod.BLUEPRINT_TASKS;
        tasks.enqueueSite(level, village, def, origin);
        helper.assertTrue(tasks.checkCompleted(level, village) == 0, "an unbuilt site counted as finished");
        // Builders would place these one by one; place them all at once.
        for (var p : BlueprintStructureLoader.resolvePlacements(level, def, origin)) {
            level.setBlock(p.worldPos(), p.state(), 2);
        }
        helper.assertTrue(tasks.checkCompleted(level, village) == 1, "finished site not detected");
        var rooms = HearthServices.buildingsOrStub().getRooms(village, def.roomType());
        helper.assertTrue(rooms.stream().anyMatch(r -> r.valid()), "finished " + def.displayName() + " did not register a valid "
                + def.roomType() + " room");
        helper.assertTrue(tasks.getActiveSites(level, village).isEmpty(), "site still listed as active");
        helper.succeed();
    }
}
