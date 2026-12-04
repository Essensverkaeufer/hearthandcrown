package com.hearthandcrown.worldsim;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Raid size and composition scale with the village (#101). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class RaidCompositionGameTests {

    private static final List<EntityType<?>> COMMON = List.of(EntityType.PILLAGER, EntityType.VINDICATOR);
    private static final List<EntityType<?>> ELITE = List.of(EntityType.EVOKER);

    private RaidCompositionGameTests() {
    }

    private static long count(List<EntityType<?>> raid, EntityType<?> type) {
        return raid.stream().filter(t -> t == type).count();
    }

    @GameTest(template = "test_floor")
    public static void smallVillageFacesScoutsOnly(GameTestHelper helper) {
        int strength = VillageDefense.strength(0, 1, 3);
        var raid = VillageDefense.composition(strength, 1, 0, RandomSource.create(1), COMMON, ELITE);
        helper.assertTrue(raid.size() == strength && strength <= 4, "small raid size " + strength);
        helper.assertTrue(count(raid, EntityType.EVOKER) == 0, "peasant villages see no elites: " + raid);
        helper.assertTrue(raid.get(0) == EntityType.PILLAGER && raid.get(1) == EntityType.PILLAGER, "scouts first");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void richVillageFacesElites(GameTestHelper helper) {
        int strength = VillageDefense.strength(800, 4, 30);
        var raid = VillageDefense.composition(strength, 4, 800, RandomSource.create(2), COMMON, ELITE);
        helper.assertTrue(strength == 16, "rich raid should hit the cap, got " + strength);
        long elites = count(raid, EntityType.EVOKER);
        helper.assertTrue(elites >= 2 && elites <= strength / 4, "elites " + elites + " in " + raid);
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void raidTagsResolve(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENTITY_TYPE);
        for (String name : List.of("raid_reinforcements", "raid_elites")) {
            var tag = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("hearthandcrown", name));
            helper.assertTrue(registry.getTag(tag).map(t -> t.size() >= 2).orElse(false), name + " missing or empty");
        }
        helper.succeed();
    }
}
