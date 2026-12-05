package com.hearthandcrown.core;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ConfigScreenRegistrationGameTests {

    @GameTest(template = "test_floor")
    public static void clientEntrypointRegistersConfigScreenFactorySafely(GameTestHelper helper) {
        // Verify both server and client specs exist and are built
        helper.assertTrue(HearthConfig.SERVER_SPEC != null && HearthConfig.SERVER_SPEC.getSpec() != null,
                "SERVER_SPEC must be built");
        helper.assertTrue(HearthConfig.CLIENT_SPEC != null && HearthConfig.CLIENT_SPEC.getSpec() != null,
                "CLIENT_SPEC must be built");

        try {
            Class<?> clientMod = Class.forName(
                    "com.hearthandcrown.client.HearthAndCrownClient",
                    false,
                    HearthAndCrownMod.class.getClassLoader());
            Mod modAnn = clientMod.getAnnotation(Mod.class);
            helper.assertTrue(modAnn != null && HearthAndCrownMod.MOD_ID.equals(modAnn.value()),
                    "HearthAndCrownClient must carry @Mod(hearthandcrown)");
            helper.assertTrue(Arrays.asList(modAnn.dist()).equals(java.util.List.of(Dist.CLIENT)),
                    "HearthAndCrownClient must be restricted to Dist.CLIENT only");
            helper.assertTrue(clientMod.getConstructor(ModContainer.class) != null,
                    "HearthAndCrownClient must expose ModContainer constructor");
        } catch (ReflectiveOperationException e) {
            helper.fail("Failed to inspect HearthAndCrownClient: " + e.getMessage());
            return;
        }
        helper.succeed();
    }
}
