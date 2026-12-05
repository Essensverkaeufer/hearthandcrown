package com.hearthandcrown.worldsim;

import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class RegionalTradeGameTests {
    private RegionalTradeGameTests() {}

    @GameTest(template = "test_floor")
    public static void regionalQuotesAndDistancesSurviveSave(GameTestHelper helper) {
        var level = helper.getLevel();
        var registry = level.registryAccess();
        var wheat = ResourceLocation.withDefaultNamespace("wheat");
        var goods = TradeGoods.get(level.getServer());
        var good = goods.get(wheat);
        helper.assertTrue(good != null, "The trade catalog must load wheat");
        int local = RegionalTrade.distance(1);
        int distant = RegionalTrade.distance(3);
        int localQuote = RegionalTrade.quote(good, 48, 48, 0, local, false, false);
        int farQuote = RegionalTrade.quote(good, 48, 48, 0, distant, false, false);
        helper.assertTrue(farQuote > localQuote
                        && RegionalTrade.travelTicks(distant) > RegionalTrade.travelTicks(local)
                        && RegionalTrade.restTicks(distant) > RegionalTrade.restTicks(local),
                "A farther route must return less often and earn a larger export margin");
        helper.assertTrue(RegionalTrade.quote(good, 48, 48, 0, distant, true, false) == farQuote + 1,
                "Specialized partners must value their selected item more");

        var ledger = new TradeLedger();
        var route = new TradeLedger.Route(UUID.randomUUID(), UUID.randomUUID(), 3,
                helper.absolutePos(BlockPos.ZERO), wheat, 16, false, RegionalTrade.travelTicks(distant), farQuote);
        ledger.routes.put(route.id, route);
        var tag = ledger.save(new CompoundTag(), registry);
        helper.assertTrue(SavedDataMigration.readVersion(tag) > 0, "The trade ledger must write its data version");
        var restored = TradeLedger.load(tag, registry).routes.get(route.id);
        helper.assertTrue(restored != null && restored.distance == distant && restored.price == farQuote
                        && restored.next == route.next,
                "Distance, quote and arrival schedule must survive a save");

        tag.remove(SavedDataMigration.KEY_DATA_VERSION);
        tag.getList("Routes", Tag.TAG_COMPOUND).getCompound(0).remove("Distance");
        var migrated = TradeLedger.load(tag, registry).routes.get(route.id);
        helper.assertTrue(migrated != null && migrated.distance == distant && migrated.price == farQuote
                        && migrated.next == route.next,
                "Existing routes must derive a distance without disturbing an active shipment");
        helper.succeed();
    }
}
