package com.hearthandcrown.client;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.glfw.GLFW;

/**
 * RTS Command Mode: toggles a top-down planning camera for assigning villagers,
 * placing blueprints, and setting guard patrol waypoints.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class RtsCommandMode {
    public static final KeyMapping TOGGLE_RTS_KEY = new KeyMapping(
            "key.hearthandcrown.toggle_rts",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.hearthandcrown"
    );

    public static final KeyMapping OPEN_LEDGER_KEY = new KeyMapping(
            "key.hearthandcrown.open_ledger",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.hearthandcrown"
    );

    private static boolean active = false;
    private static float zoomHeight = 26.0f;

    private RtsCommandMode() {
    }

    public static boolean isActive() {
        return active;
    }

    public static void toggle() {
        active = !active;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.translatable(active
                            ? "message.hearthandcrown.rts.enabled"
                            : "message.hearthandcrown.rts.disabled"),
                    true);
        }
    }

    public static void adjustZoom(float delta) {
        zoomHeight = Math.clamp(zoomHeight + delta, 12.0f, 56.0f);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            active = false;
            return;
        }
        while (TOGGLE_RTS_KEY.consumeClick()) {
            toggle();
        }
        while (OPEN_LEDGER_KEY.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new TownLedgerScreen());
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!active) {
            return;
        }
        event.setPitch(62.0f);
    }

    @EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_RTS_KEY);
            event.register(OPEN_LEDGER_KEY);
        }
    }
}
