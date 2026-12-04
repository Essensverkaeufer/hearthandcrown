package com.hearthandcrown.compat;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CarryOnBlacklistGameTests {
    private static final TagKey<EntityType<?>> CARRYON_ENTITY_BLACKLIST =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("carryon", "entity_blacklist"));
    private static final TagKey<Block> CARRYON_BLOCK_BLACKLIST =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("carryon", "block_blacklist"));

    @GameTest(template = "test_floor")
    public static void villagerAndTownBlocksAreInCarryOnBlacklist(GameTestHelper helper) {
        EntityType<?> villagerType = BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "town_villager"));
        helper.assertTrue(villagerType.is(CARRYON_ENTITY_BLACKLIST),
                "town_villager must be in carryon:entity_blacklist");

        helper.assertTrue(HearthAndCrownMod.TOWN_HALL_LECTERN.get().defaultBlockState().is(CARRYON_BLOCK_BLACKLIST),
                "town_hall_lectern must be in carryon:block_blacklist");

        for (var entry : HearthAndCrownMod.ROOM_SIGNS.entrySet()) {
            helper.assertTrue(entry.getValue().get().defaultBlockState().is(CARRYON_BLOCK_BLACKLIST),
                    "room_sign_" + entry.getKey() + " must be in carryon:block_blacklist");
        }
        helper.succeed();
    }
}
