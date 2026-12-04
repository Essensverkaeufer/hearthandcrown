package com.hearthandcrown.building;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.net.BlueprintCatalogPayload;
import com.hearthandcrown.core.HearthAndCrownMod;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class DataDrivenBlueprintGameTests {

    @GameTest(template = "test_floor")
    public static void dataDrivenBlueprintJsonLoadsIntoCatalog(GameTestHelper helper) {
        List<BlueprintManager.BlueprintDefinition> initial = BlueprintManager.getServerCatalog();
        helper.assertTrue(initial.stream().anyMatch(b -> b.id().getPath().equals("blueprints/peasant_cottage")),
                "Starter peasant_cottage blueprint must be loaded from datapack JSON");

        List<BlueprintManager.BlueprintDefinition> snapshot = List.copyOf(initial);
        try {
            String testJson = """
                    {
                      "display_name": "Custom Test Hall",
                      "room_type": "TOWN_HALL",
                      "tier": 2,
                      "structure": "testpack:blueprints/custom_hall",
                      "width": 12,
                      "height": 8,
                      "depth": 10
                    }
                    """;
            Map<ResourceLocation, JsonElement> map = new HashMap<>();
            map.put(ResourceLocation.fromNamespaceAndPath("testpack", "custom_hall"),
                    JsonParser.parseString(testJson));
            BlueprintManager.loadFromJsonMap(map);

            List<BlueprintManager.BlueprintDefinition> loaded = new BlueprintManager().getCatalog();
            helper.assertTrue(loaded.size() == 1, "Expected 1 custom blueprint in catalog");
            BlueprintManager.BlueprintDefinition def = loaded.getFirst();
            helper.assertTrue("Custom Test Hall".equals(def.displayName()), "displayName mismatch");
            helper.assertTrue(def.roomType() == RoomType.TOWN_HALL, "roomType mismatch");
            helper.assertTrue(def.tier() == 2 && def.width() == 12 && def.height() == 8 && def.depth() == 10,
                    "dimensions/tier mismatch");

            // Payload round-trip
            BlueprintCatalogPayload payload = new BlueprintCatalogPayload(loaded);
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                    Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                BlueprintCatalogPayload.CODEC.encode(buf, payload);
                BlueprintCatalogPayload decoded = BlueprintCatalogPayload.CODEC.decode(buf);
                helper.assertTrue(decoded.catalog().size() == 1, "decoded catalog size mismatch");
                helper.assertTrue("Custom Test Hall".equals(decoded.catalog().getFirst().displayName()),
                        "decoded displayName mismatch");
            } finally {
                buf.release();
            }
        } finally {
            // Restore original server catalog
            BlueprintManager.setClientCatalog(snapshot);
            BlueprintManager.clearClientCatalog();
            // Reload original JSONs via helper
            Map<ResourceLocation, JsonElement> restore = new HashMap<>();
            for (BlueprintManager.BlueprintDefinition b : snapshot) {
                com.google.gson.JsonObject o = new com.google.gson.JsonObject();
                o.addProperty("display_name", b.displayName());
                o.addProperty("room_type", b.roomType().name());
                o.addProperty("tier", b.tier());
                o.addProperty("structure", b.id().toString());
                o.addProperty("width", b.width());
                o.addProperty("height", b.height());
                o.addProperty("depth", b.depth());
                restore.put(b.id(), o);
            }
            BlueprintManager.loadFromJsonMap(restore);
        }
        helper.succeed();
    }
}
