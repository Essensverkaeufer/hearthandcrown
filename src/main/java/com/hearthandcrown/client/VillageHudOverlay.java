package com.hearthandcrown.client;

import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.client.ui.ParchmentUiKit;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Compact parchment HUD inside village borders (population, happiness %, treasury, alerts)
 * and RTS Command Mode banner.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class VillageHudOverlay {

    private VillageHudOverlay() {
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        boolean inVillage = ClientVillageSnapshot.isInVillage();
        boolean rts = RtsCommandMode.isActive();
        if (!inVillage && !rts) {
            return;
        }

        GuiGraphics gfx = event.getGuiGraphics();
        int x = 10;
        int y = 10;
        int w = 220;
        boolean hasAlert = !ClientVillageSnapshot.getActiveAlert().isEmpty();
        int h = rts ? (hasAlert ? 56 : 44) : (hasAlert ? 44 : 32);

        ParchmentUiKit.drawHudBanner(gfx, x, y, w, h);

        if (inVillage) {
            gfx.drawString(mc.font, ClientVillageSnapshot.getVillageName(), x + 8, y + 6, ParchmentUiKit.GOLD_BORDER);
            String stats = "Pop: " + ClientVillageSnapshot.getPopulation()
                    + "  |  Mood: " + ClientVillageSnapshot.getHappinessPercent() + "%"
                    + "  |  " + ClientVillageSnapshot.getTreasuryEmeralds() + " Em";
            gfx.drawString(mc.font, stats, x + 8, y + 18, ParchmentUiKit.TEXT_CREAM);
            if (hasAlert) {
                gfx.drawString(mc.font, "! " + ClientVillageSnapshot.getActiveAlert(), x + 8, y + 30, ParchmentUiKit.TEXT_ALERT);
            }
        } else {
            gfx.drawString(mc.font, Component.translatable("hud.hearthandcrown.rts_title"), x + 8, y + 6, ParchmentUiKit.GOLD_BORDER);
            gfx.drawString(mc.font, Component.translatable("hud.hearthandcrown.rts_hint"), x + 8, y + 19, ParchmentUiKit.TEXT_CREAM);
        }

        if (rts && inVillage) {
            gfx.drawString(mc.font, Component.translatable("hud.hearthandcrown.rts_hint"), x + 8, y + h - 12, ParchmentUiKit.TEXT_MUTED);
        }
    }
}
