package com.hearthandcrown.core;

import com.hearthandcrown.core.village.VillageNameGenerator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillageNameGeneratorGameTests {

    @GameTest(template = "test_floor")
    public static void fiftyGeneratedNamesAreNonEmptyAndMostlyUnique(GameTestHelper helper) {
        Set<String> unique = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            String name = VillageNameGenerator.generate(helper.getLevel().getRandom());
            helper.assertTrue(name != null && !name.isBlank() && name.length() >= 5,
                    "Generated village name must be non-empty: " + name);
            unique.add(name);
        }
        helper.assertTrue(unique.size() >= 35,
                "Expected mostly unique names out of 50, got " + unique.size());
        helper.succeed();
    }
}
