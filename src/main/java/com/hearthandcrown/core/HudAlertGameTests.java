package com.hearthandcrown.core;

import com.hearthandcrown.api.event.DisasterEvent;
import com.hearthandcrown.api.event.RaidTriggeredEvent;
import com.hearthandcrown.api.event.TradeCaravanArrivedEvent;
import com.hearthandcrown.api.model.DisasterType;
import com.hearthandcrown.core.net.VillageNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class HudAlertGameTests {

    @GameTest(template = "test_floor")
    public static void eventsPopulateAndExpireHudAlerts(GameTestHelper helper) {
        UUID vid = UUID.randomUUID();
        long now = helper.getLevel().getServer().overworld().getGameTime();

        NeoForge.EVENT_BUS.post(new DisasterEvent(vid, DisasterType.FIRE, BlockPos.ZERO));
        helper.assertTrue(VillageNetwork.getActiveAlert(vid, now).startsWith("[FIRE]"), "Fire alert missing");

        NeoForge.EVENT_BUS.post(new RaidTriggeredEvent(vid, 3, BlockPos.ZERO));
        helper.assertTrue(VillageNetwork.getActiveAlert(vid, now).startsWith("[RAID]"), "Raid alert missing");

        NeoForge.EVENT_BUS.post(new TradeCaravanArrivedEvent(vid, "Riverford", List.of()));
        helper.assertTrue(VillageNetwork.getActiveAlert(vid, now).startsWith("[CARAVAN]"), "Caravan alert missing");

        helper.assertTrue(VillageNetwork.getActiveAlert(vid, now + 500).isEmpty(), "Alert should expire after 400 ticks");
        helper.succeed();
    }
}
