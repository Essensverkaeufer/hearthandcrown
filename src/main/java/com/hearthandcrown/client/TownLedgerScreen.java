package com.hearthandcrown.client;

import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.client.ui.ParchmentUiKit;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Vanilla-styled Town Ledger screen with Roster, Economy, Blueprints, and Trade/Expeditions tabs.
 */
public class TownLedgerScreen extends Screen {
    private enum Tab {
        OVERVIEW("Overview"),
        ROSTER("Villagers"),
        ECONOMY("Economy"),
        BLUEPRINTS("Blueprints"),
        TRADE("Trade");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private Tab activeTab = Tab.OVERVIEW;
    private final BlueprintManager blueprintManager = new BlueprintManager();

    public TownLedgerScreen() {
        super(Component.translatable("screen.hearthandcrown.town_ledger"));
        HearthClientSounds.playPageTurn();
    }

    @Override
    protected void init() {
        int panelWidth = 340;
        int left = (width - panelWidth) / 2;
        int top = (height - 220) / 2;

        int tabW = panelWidth / Tab.values().length;
        int idx = 0;
        for (Tab tab : Tab.values()) {
            final Tab t = tab;
            addRenderableWidget(Button.builder(Component.literal(tab.label), btn -> {
                        if (activeTab != t) {
                            activeTab = t;
                            HearthClientSounds.playPageTurn();
                        }
                    })
                    .bounds(left + idx * tabW, top - 24, tabW - 2, 20)
                    .build());
            idx++;
        }

        addRenderableWidget(Button.builder(Component.literal("Close"), btn -> onClose())
                .bounds(left + panelWidth - 64, top + 194, 56, 20)
                .build());
    }

    /**
     * Since 1.20.5 {@code Screen.render} blurs the background itself, so the panel must be drawn
     * here (after the blur) and the text after {@code super.render}, or both end up blurred.
     */
    @Override
    public void renderBackground(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gfx, mouseX, mouseY, partialTick);
        ParchmentUiKit.drawParchmentPanel(gfx, (width - 340) / 2, (height - 220) / 2, 340, 220);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        int panelWidth = 340;
        int panelHeight = 220;
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        gfx.drawCenteredString(font, title.getString() + " — " + activeTab.label, width / 2, top + 10, ParchmentUiKit.GOLD_BORDER);

        int contentX = left + 16;
        int contentY = top + 30;
        switch (activeTab) {
            case OVERVIEW -> {
                ParchmentUiKit.drawSectionHeader(gfx, font, ClientVillageSnapshot.getVillageName(), contentX, contentY, panelWidth - 32);
                gfx.drawString(font, "Population: " + ClientVillageSnapshot.getPopulation(), contentX, contentY + 18, ParchmentUiKit.TEXT_CREAM);
                gfx.drawString(font, "Average Happiness: " + ClientVillageSnapshot.getHappinessPercent() + "%", contentX, contentY + 32, ParchmentUiKit.TEXT_CREAM);
                gfx.drawString(font, "Treasury: " + ClientVillageSnapshot.getTreasuryEmeralds() + " Emeralds", contentX, contentY + 46, ParchmentUiKit.TEXT_CREAM);
                gfx.drawString(font, "[V] RTS Mode  |  Shift+Scroll Blueprints", contentX, contentY + 68, ParchmentUiKit.TEXT_MUTED);
            }
            case ROSTER -> {
                List<VillageSnapshotPayload.VillagerSummary> roster = ClientVillageSnapshot.getRoster();
                if (roster.isEmpty()) {
                    gfx.drawString(font, "No villagers registered in active village.", contentX, contentY, ParchmentUiKit.TEXT_MUTED);
                } else {
                    int max = Math.min(10, roster.size());
                    for (int i = 0; i < max; i++) {
                        VillageSnapshotPayload.VillagerSummary v = roster.get(i);
                        gfx.drawString(font,
                                v.name() + " [" + v.tier() + "] — " + v.profession()
                                        + " (" + v.happiness() + "%)",
                                contentX, contentY + i * 14, ParchmentUiKit.TEXT_CREAM);
                    }
                }
            }
            case ECONOMY -> {
                ParchmentUiKit.drawSectionHeader(gfx, font, "Taxes & Needs", contentX, contentY, panelWidth - 32);
                gfx.drawString(font, "Treasury Balance: " + ClientVillageSnapshot.getTreasuryEmeralds() + " Emeralds", contentX, contentY + 18, ParchmentUiKit.TEXT_CREAM);
                gfx.drawString(font, "Citizens auto-promote when tier needs stay >= 80%.", contentX, contentY + 34, ParchmentUiKit.TEXT_MUTED);
            }
            case BLUEPRINTS -> {
                List<BlueprintManager.BlueprintDefinition> list = blueprintManager.getCatalog();
                int maxShow = Math.min(10, list.size());
                for (int i = 0; i < maxShow; i++) {
                    BlueprintManager.BlueprintDefinition bp = list.get(i);
                    gfx.drawString(font,
                            "• " + bp.displayName() + " (T" + bp.tier() + " · " + bp.width() + "x" + bp.depth() + ")",
                            contentX, contentY + i * 14, ParchmentUiKit.TEXT_CREAM);
                }
            }
            case TRADE -> {
                ParchmentUiKit.drawSectionHeader(gfx, font, "Trade Routes & Expeditions", contentX, contentY, panelWidth - 32);
                gfx.drawString(font, "Build a Market & Town Hall to unlock simulated neighbor trade.", contentX, contentY + 18, ParchmentUiKit.TEXT_MUTED);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
