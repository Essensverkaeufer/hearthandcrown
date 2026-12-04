package com.hearthandcrown.client;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Minimal vanilla-styled top-left HUD banner shown during RTS Command Mode.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class VillageHudOverlay {

    private VillageHudOverlay() {
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!RtsCommandMode.isActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        GuiGraphics gfx = event.getGuiGraphics();
        int x = 10;
        int y = 10;
        int w = 196;
        int h = 34;

        gfx.fill(x, y, x + w, y + h, 0xB01B1612);
        gfx.renderOutline(x, y, w, h, 0xFFD4AF37);

        gfx.drawString(mc.font, Component.translatable("hud.hearthandcrown.rts_title"), x + 8, y + 6, 0xFFD4AF37);
        gfx.drawString(mc.font, Component.translatable("hud.hearthandcrown.rts_hint"), x + 8, y + 19, 0xFFE6DEC8);
    }
}
