package com.hearthandcrown.core.debug;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** /hcdebug demovillage builds a working village (#226). Own batch: it builds ~60 blocks around. */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class DemoVillageGameTests {

    private DemoVillageGameTests() {
    }

    @GameTest(template = "test_field", batch = "demo", timeoutTicks = 200)
    public static void demoVillageHasValidRoomsAndWorkers(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            var r = DemoVillage.build(helper.getLevel(), helper.absolutePos(new BlockPos(7, 2, 3)), player);
            helper.assertTrue(r.rooms() == DemoVillage.LAYOUT.size(), "expected " + DemoVillage.LAYOUT.size() + " plots, got " + r.rooms());
            helper.assertTrue(r.validRooms() == r.rooms(), "only " + r.validRooms() + "/" + r.rooms() + " rooms validated");
            helper.assertTrue(r.villagers() >= 3 + DemoVillage.WORKERS.size(), "villagers: " + r.villagers());
            var jobs = HearthServices.villagerRegistryOrStub().getVillagers(r.village().villageId()).stream()
                    .map(p -> p.getProfession()).toList();
            for (ProfessionType job : DemoVillage.WORKERS) {
                helper.assertTrue(jobs.contains(job), "no " + job + " in " + jobs);
            }
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
