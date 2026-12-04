package com.hearthandcrown.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Shared vanilla-faithful parchment & stone UI widget helpers reusable across client screens.
 */
public final class ParchmentUiKit {
    public static final int PARCHMENT_BG = 0xE8241E18;
    public static final int PARCHMENT_HUD_BG = 0xB81B1612;
    public static final int GOLD_BORDER = 0xFFD4AF37;
    public static final int STONE_BORDER = 0xFF6B6257;
    public static final int TEXT_CREAM = 0xFFE6DEC8;
    public static final int TEXT_MUTED = 0xFFB8B0A0;
    public static final int TEXT_ALERT = 0xFFE05545;

    private ParchmentUiKit() {
    }

    public static void drawParchmentPanel(GuiGraphics gfx, int x, int y, int width, int height) {
        gfx.fill(x, y, x + width, y + height, PARCHMENT_BG);
        gfx.renderOutline(x, y, width, height, GOLD_BORDER);
        gfx.renderOutline(x + 2, y + 2, width - 4, height - 4, STONE_BORDER);
    }

    public static void drawHudBanner(GuiGraphics gfx, int x, int y, int width, int height) {
        gfx.fill(x, y, x + width, y + height, PARCHMENT_HUD_BG);
        gfx.renderOutline(x, y, width, height, GOLD_BORDER);
    }

    public static void drawSectionHeader(GuiGraphics gfx, Font font, String text, int x, int y, int width) {
        gfx.drawString(font, text, x, y, GOLD_BORDER);
        gfx.fill(x, y + 10, x + width, y + 11, STONE_BORDER);
    }

    public static void drawBadge(GuiGraphics gfx, Font font, String text, int x, int y, int bgColor, int textColor) {
        int w = font.width(text) + 8;
        gfx.fill(x, y, x + w, y + 12, bgColor);
        gfx.renderOutline(x, y, w, 12, GOLD_BORDER);
        gfx.drawString(font, text, x + 4, y + 2, textColor);
    }
}
