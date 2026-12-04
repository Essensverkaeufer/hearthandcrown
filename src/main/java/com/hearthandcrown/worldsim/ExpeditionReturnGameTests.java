package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Expedition returns: recruit joins the village, members get a clickable summary (#103). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class ExpeditionReturnGameTests {

    private ExpeditionReturnGameTests() {
    }

    private static boolean hasClaimLink(Component c) {
        ClickEvent click = c.getStyle().getClickEvent();
        if (click != null && click.getValue().equals("/hcexpedition claim")) return true;
        return c.getSiblings().stream().anyMatch(ExpeditionReturnGameTests::hasClaimLink);
    }

    @GameTest(template = "test_floor")
    public static void recruitJoinsAndSummaryLinksClaim(GameTestHelper helper) {
        var level = helper.getLevel();
        var town = VillageSavedData.get(level).createVillage("Homecoming", helper.absolutePos(new BlockPos(2, 1, 2)),
                UUID.randomUUID());
        var ledger = ExpeditionLedger.get(level);
        var party = new ExpeditionLedger.Party(UUID.randomUUID(), town.villageId(), "coast", level.getGameTime(),
                List.of(), new java.util.ArrayList<>(List.of(new ItemStack(Items.BRICK, 4))), true, false);
        ledger.parties.put(town.villageId(), party);
        try {
            VillageExpeditions.returnParty(level, ledger, party);
            helper.assertTrue(party.returned, "party not marked returned");
            var people = HearthServices.villagerRegistryOrStub().getVillagers(town.villageId());
            helper.assertTrue(people.size() == 1, "recruit should join the village, found " + people.size());
            Component summary = VillageExpeditions.returnSummary(party, people.getFirst().getFullName());
            helper.assertTrue(hasClaimLink(summary), "summary has no clickable claim");
            people.forEach(p -> level.getEntity(p.getVillagerId()).discard());
        } finally {
            ledger.parties.remove(town.villageId());
        }
        helper.succeed();
    }
}
