package com.hearthandcrown.client;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client-only mod entrypoint registering NeoForge's built-in {@link ConfigurationScreen}
 * so Hearth & Crown's client and server configs can be edited from the Mods screen (#228).
 */
@Mod(value = HearthAndCrownMod.MOD_ID, dist = Dist.CLIENT)
public final class HearthAndCrownClient {

    public HearthAndCrownClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
