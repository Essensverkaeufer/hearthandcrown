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

        var bp = BlueprintGhostRenderer.getActiveBlueprint();
        if (rts && bp != null) {
            int by = y + h + 6;
            int bh = 54;
            ParchmentUiKit.drawHudBanner(gfx, x, by, w, bh);
            int deg = BlueprintGhostRenderer.getRotationSteps() * 90;
            String status = BlueprintGhostRenderer.isLastValid() ? "Ready" : "Blocked";
            int statusCol = BlueprintGhostRenderer.isLastValid() ? 0xFF55E070 : ParchmentUiKit.TEXT_ALERT;
            gfx.drawString(mc.font, bp.displayName() + " (" + deg + "°)", x + 8, by + 6, ParchmentUiKit.GOLD_BORDER);
            gfx.drawString(mc.font, "Status: " + status + " | Size: "
                    + BlueprintGhostRenderer.rotatedWidth(bp) + "x" + BlueprintGhostRenderer.rotatedDepth(bp),
                    x + 8, by + 18, statusCol);
            int estMats = Math.max(20, bp.width() * bp.depth() + (bp.width() + bp.depth()) * 4);
            gfx.drawString(mc.font, "Est. Wood/Stone: ~" + estMats + " blocks", x + 8, by + 30, ParchmentUiKit.TEXT_CREAM);
            gfx.drawString(mc.font, "[LMB] Place  |  [R] Rotate  |  [RMB] Cancel", x + 8, by + 42, ParchmentUiKit.TEXT_MUTED);
        }
    }
}
