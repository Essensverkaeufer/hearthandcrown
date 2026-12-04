package com.hearthandcrown.client;

import com.hearthandcrown.building.BlueprintManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Minimal vanilla-styled Town Ledger screen for inspecting villagers, economy, and blueprints.
 */
public class TownLedgerScreen extends Screen {
    private enum Tab {
        OVERVIEW("Overview"),
        ROSTER("Villagers"),
        BLUEPRINTS("Blueprints"),
        TRADE("Trade & Expeditions");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private Tab activeTab = Tab.OVERVIEW;
    private final BlueprintManager blueprintManager = new BlueprintManager();

    public TownLedgerScreen() {
        super(Component.translatable("screen.hearthandcrown.town_ledger"));
    }

    @Override
    protected void init() {
        int panelWidth = 320;
        int left = (width - panelWidth) / 2;
        int top = (height - 210) / 2;

        int tabW = panelWidth / Tab.values().length;
        int idx = 0;
        for (Tab tab : Tab.values()) {
            final Tab t = tab;
            addRenderableWidget(Button.builder(Component.literal(tab.label), btn -> activeTab = t)
                    .bounds(left + idx * tabW, top - 24, tabW - 2, 20)
                    .build());
            idx++;
        }

        addRenderableWidget(Button.builder(Component.literal("Close"), btn -> onClose())
                .bounds(left + panelWidth - 60, top + 184, 60, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        renderBackground(gfx, mouseX, mouseY, partialTick);
        int panelWidth = 320;
        int panelHeight = 210;
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        gfx.fill(left, top, left + panelWidth, top + panelHeight, 0xE8241E18);
        gfx.renderOutline(left, top, panelWidth, panelHeight, 0xFFD4AF37);

        gfx.drawCenteredString(font, title.getString() + " — " + activeTab.label, width / 2, top + 10, 0xFFD4AF37);

        int contentY = top + 30;
        switch (activeTab) {
            case OVERVIEW -> {
                gfx.drawString(font, "Town Charter: Active", left + 16, contentY, 0xFFE6DEC8);
                gfx.drawString(font, "Use [V] to toggle RTS Planning Mode.", left + 16, contentY + 14, 0xFFB8B0A0);
                gfx.drawString(font, "Place Room Signs inside enclosed buildings.", left + 16, contentY + 28, 0xFFB8B0A0);
            }
            case ROSTER -> {
                gfx.drawString(font, "Villager Roster syncs with TownVillager entities.", left + 16, contentY, 0xFFE6DEC8);
            }
            case BLUEPRINTS -> {
                List<BlueprintManager.BlueprintDefinition> list = blueprintManager.getCatalog();
                int maxShow = Math.min(9, list.size());
                for (int i = 0; i < maxShow; i++) {
                    BlueprintManager.BlueprintDefinition bp = list.get(i);
                    gfx.drawString(font,
                            "• " + bp.displayName() + " (T" + bp.tier() + " · " + bp.width() + "x" + bp.depth() + ")",
                            left + 16, contentY + i * 14, 0xFFE6DEC8);
                }
            }
            case TRADE -> {
                gfx.drawString(font, "Simulated Neighbor Trade & Expeditions", left + 16, contentY, 0xFFE6DEC8);
                gfx.drawString(font, "Build a Market & Town Hall to unlock routes.", left + 16, contentY + 14, 0xFFB8B0A0);
            }
        }

        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
