package com.hearthandcrown.client;

import com.hearthandcrown.client.ui.ClientBlueprintMaterials;
import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.client.ui.ParchmentUiKit;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.HearthConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Compact parchment HUD inside village borders (population, happiness %, treasury, alerts)
 * and RTS Command Mode banner. Hidden with F1 or when another screen is open.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class VillageHudOverlay {

    private VillageHudOverlay() {
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null) {
            return;
        }
        boolean inVillage = ClientVillageSnapshot.isInVillage();
        boolean rts = RtsCommandMode.isActive();
        if (!inVillage && !rts) {
            return;
        }

        GuiGraphics gfx = event.getGuiGraphics();
        int x = HearthConfig.CLIENT_SPEC.isLoaded() ? HearthConfig.CLIENT.hudX.get() : 10;
        int y = HearthConfig.CLIENT_SPEC.isLoaded() ? HearthConfig.CLIENT.hudY.get() : 10;
        float scale = HearthConfig.CLIENT_SPEC.isLoaded() ? HearthConfig.CLIENT.hudScale.get().floatValue() : 1.0f;

        String alert = ClientVillageSnapshot.getActiveAlert();
        boolean hasAlert = !alert.isEmpty();
        int w = 228;
        int h = rts ? (hasAlert ? 58 : 44) : (hasAlert ? 46 : 32);

        gfx.pose().pushPose();
        gfx.pose().translate(x, y, 0);
        gfx.pose().scale(scale, scale, 1.0f);

        ParchmentUiKit.drawHudBanner(gfx, 0, 0, w, h);

        if (inVillage) {
            var banner = ClientVillageSnapshot.getBanner();
            int nameX = 8;
            if (!banner.isEmpty()) {
                gfx.renderItem(banner, 6, 4);
                nameX = 25;
            }
            gfx.drawString(mc.font, ClientVillageSnapshot.getVillageName(), nameX, 6, ParchmentUiKit.GOLD_BORDER);
            String seasonLabel = formatSeason(ClientVillageSnapshot.getSeason());
            int seasonX = w - mc.font.width(seasonLabel) - 8;
            gfx.drawString(mc.font, seasonLabel, seasonX, 6, seasonColor(ClientVillageSnapshot.getSeason()));
            String stats = "Pop: " + ClientVillageSnapshot.getPopulation()
                    + "  |  Mood: " + ClientVillageSnapshot.getHappinessPercent() + "%"
                    + "  |  " + ClientVillageSnapshot.getTreasuryEmeralds() + " Em";
            gfx.drawString(mc.font, stats, 8, 18, ParchmentUiKit.TEXT_CREAM);
            if (hasAlert) {
                int iconColor = alertColor(alert);
                gfx.fill(8, 31, 14, 37, iconColor);
                gfx.drawString(mc.font, alert, 18, 30, iconColor);
            }
        } else {
            gfx.drawString(mc.font, Component.translatable("hud.hearthandcrown.rts_title"), 8, 6, ParchmentUiKit.GOLD_BORDER);
            gfx.drawString(mc.font, Component.translatable("hud.hearthandcrown.rts_hint"), 8, 19, ParchmentUiKit.TEXT_CREAM);
        }

        if (rts && inVillage) {
            gfx.drawString(mc.font, Component.translatable("hud.hearthandcrown.rts_hint"), 8, h - 12, ParchmentUiKit.TEXT_MUTED);
        }

        gfx.pose().popPose();

        var bp = BlueprintGhostRenderer.getActiveBlueprint();
        if (rts && bp != null) {
            var mats = ClientBlueprintMaterials.getEntriesFor(bp.id());
            int shownMats = Math.min(6, mats.size());
            int by = y + h + 6;
            int bh = 44 + Math.max(1, shownMats) * 11;
            ParchmentUiKit.drawHudBanner(gfx, x, by, w, bh);
            int deg = BlueprintGhostRenderer.getRotationSteps() * 90;
            String status = BlueprintGhostRenderer.isLastValid() ? "Ready" : "Blocked";
            int statusCol = BlueprintGhostRenderer.isLastValid() ? 0xFF55E070 : ParchmentUiKit.TEXT_ALERT;
            gfx.drawString(mc.font, bp.displayName() + " (" + deg + "°)", x + 8, by + 6, ParchmentUiKit.GOLD_BORDER);
            gfx.drawString(mc.font, "Status: " + status + " | Size: "
                    + BlueprintGhostRenderer.rotatedWidth(bp) + "x" + BlueprintGhostRenderer.rotatedDepth(bp),
                    x + 8, by + 18, statusCol);
            if (shownMats == 0) {
                gfx.drawString(mc.font, "Loading materials...", x + 8, by + 30, ParchmentUiKit.TEXT_MUTED);
            } else {
                for (int i = 0; i < shownMats; i++) {
                    var m = mats.get(i);
                    int col = m.hasEnough() ? 0xFF55E070 : ParchmentUiKit.TEXT_ALERT;
                    gfx.drawString(mc.font, m.itemName() + ": " + m.inWarehouse() + "/" + m.needed(),
                            x + 8, by + 30 + i * 11, col);
                }
            }
            gfx.drawString(mc.font, "[LMB] Place  |  [R] Rotate  |  [RMB] Cancel",
                    x + 8, by + bh - 12, ParchmentUiKit.TEXT_MUTED);
        }

        if (rts && RtsSelectionState.getSelectedCount() > 1) {
            int vx = (bp != null) ? (x + w + 8) : x;
            int vy = (bp != null) ? y : (y + h + 6);
            ParchmentUiKit.drawHudBanner(gfx, vx, vy, 210, 34);
            gfx.drawString(mc.font, "Selected: " + RtsSelectionState.getSelectedCount() + " villagers",
                    vx + 8, vy + 6, ParchmentUiKit.GOLD_BORDER);
            gfx.drawString(mc.font, "[RMB] Set Group Patrol", vx + 8, vy + 18, ParchmentUiKit.TEXT_MUTED);
        } else if (rts && RtsSelectionState.getSelectedVillagerId() != null) {
            var selId = RtsSelectionState.getSelectedVillagerId();
            var selected = ClientVillageSnapshot.getRoster().stream()
                    .filter(v -> selId.equals(v.villagerId()))
                    .findFirst()
                    .orElse(null);
            if (selected != null) {
                int vx = (bp != null) ? (x + w + 8) : x;
                int vy = (bp != null) ? y : (y + h + 6);
                int vw = 210;
                int vh = 56;
                ParchmentUiKit.drawHudBanner(gfx, vx, vy, vw, vh);
                gfx.drawString(mc.font, selected.name(), vx + 8, vy + 6, ParchmentUiKit.GOLD_BORDER);
                gfx.drawString(mc.font, selected.profession() + "  |  " + selected.tier(),
                        vx + 8, vy + 18, ParchmentUiKit.TEXT_CREAM);
                int moodCol = selected.happiness() >= 70 ? 0xFF55E070
                        : (selected.happiness() >= 40 ? ParchmentUiKit.GOLD_BORDER : ParchmentUiKit.TEXT_ALERT);
                gfx.drawString(mc.font, "Mood: " + selected.happiness() + "%", vx + 8, vy + 30, moodCol);
                gfx.drawString(mc.font, "[RMB] House: Assign Bed", vx + 8, vy + 42, ParchmentUiKit.TEXT_MUTED);
            }
        }

        if (rts && !ClientVillageSnapshot.getRooms().isEmpty()) {
            var hit = RtsRaycast.raycastCursor(128.0);
            if (hit instanceof net.minecraft.world.phys.BlockHitResult bhr) {
                var rooms = ClientVillageSnapshot.getRooms();
                var hovered = RtsRoomOutlineRenderer.findRoomAt(bhr.getBlockPos(), rooms);
                if (hovered == null) {
                    hovered = RtsRoomOutlineRenderer.findRoomAt(bhr.getBlockPos().above(), rooms);
                }
                if (hovered != null) {
                    int rx = x + w + 8;
                    int ry = (bp != null || RtsSelectionState.getSelectedVillagerId() != null) ? (y + 62) : y;
                    ParchmentUiKit.drawHudBanner(gfx, rx, ry, 180, 28);
                    int col = hovered.valid() ? 0xFF55E070 : ParchmentUiKit.TEXT_ALERT;
                    gfx.drawString(mc.font, hovered.roomType().replace('_', ' '), rx + 8, ry + 5, ParchmentUiKit.GOLD_BORDER);
                    gfx.drawString(mc.font, hovered.valid() ? "Status: Valid" : "Status: Invalid", rx + 8, ry + 16, col);
                }
            }
        }

        RtsCommandMode.updateDragCursor();
        if (rts && RtsCommandMode.isDraggingBox()) {
            int[] box = RtsCommandMode.getDragBoxBounds();
            gfx.fill(box[0], box[1], box[2], box[3], 0x33D8B460);
            gfx.renderOutline(box[0], box[1], Math.max(1, box[2] - box[0]), Math.max(1, box[3] - box[1]),
                    ParchmentUiKit.GOLD_BORDER);
        }
    }

    public static String formatSeason(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Spring";
        }
        return switch (raw.toUpperCase(java.util.Locale.ROOT)) {
            case "SUMMER" -> "Summer";
            case "AUTUMN" -> "Autumn";
            case "WINTER" -> "Winter";
            default -> "Spring";
        };
    }

    public static int seasonColor(String raw) {
        if (raw == null) {
            return 0xFF7BE87B;
        }
        return switch (raw.toUpperCase(java.util.Locale.ROOT)) {
            case "SUMMER" -> 0xFFFFD859;
            case "AUTUMN" -> 0xFFF2994A;
            case "WINTER" -> 0xFF8BE0FF;
            default -> 0xFF7BE87B;
        };
    }

    private static int alertColor(String alert) {
        if (alert.startsWith("[FIRE]")) {
            return 0xFFFF8C2B;
        }
        if (alert.startsWith("[ILLNESS]")) {
            return 0xFFB86BFF;
        }
        if (alert.startsWith("[CARAVAN]")) {
            return ParchmentUiKit.GOLD_BORDER;
        }
        return ParchmentUiKit.TEXT_ALERT;
    }
}
