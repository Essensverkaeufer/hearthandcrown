package com.hearthandcrown.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/**
 * Displays the first-join Hearth & Crown onboarding toast on the client.
 */
public final class OnboardingToastHandler {

    private OnboardingToastHandler() {
    }

    public static void showToast() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getToasts() == null) {
            return;
        }
        mc.getToasts().addToast(SystemToast.multiline(
                mc,
                SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                Component.literal("Hearth & Crown"),
                Component.literal("Craft a Town Charter to found a village. Keys: [V] RTS, [B] Ledger")
        ));
    }
}
