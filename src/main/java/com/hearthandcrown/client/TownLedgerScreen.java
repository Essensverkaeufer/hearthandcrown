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
import java.util.UUID;

/**
 * Vanilla-styled Town Ledger screen with Roster (paged + detail), Economy, Blueprints, and Trade/Expeditions tabs.
 */
public class TownLedgerScreen extends Screen {
    private static final int ROSTER_PAGE_SIZE = 10;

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
    private int rosterPage = 0;
    private UUID selectedVillagerId = null;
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
                        activeTab = t;
                        selectedVillagerId = null;
                        rebuildWidgets();
                    })
                    .bounds(left + idx * tabW, top - 24, tabW - 2, 20)
                    .build());
            idx++;
        }

        if (activeTab == Tab.ROSTER) {
            if (selectedVillagerId != null) {
                addRenderableWidget(Button.builder(Component.literal("< Back"), btn -> {
                            selectedVillagerId = null;
                            rebuildWidgets();
                        })
                        .bounds(left + 12, top + 194, 60, 20)
                        .build());
            } else {
                int total = ClientVillageSnapshot.getRoster().size();
                if (total > ROSTER_PAGE_SIZE) {
                    int maxPage = (total - 1) / ROSTER_PAGE_SIZE;
                    Button prev = Button.builder(Component.literal("< Prev"), btn -> {
                                rosterPage = Math.max(0, rosterPage - 1);
                                rebuildWidgets();
                            })
                            .bounds(left + 12, top + 194, 54, 20)
                            .build();
                    prev.active = rosterPage > 0;
                    addRenderableWidget(prev);

                    Button next = Button.builder(Component.literal("Next >"), btn -> {
                                rosterPage = Math.min(maxPage, rosterPage + 1);
                                rebuildWidgets();
                            })
                            .bounds(left + 70, top + 194, 54, 20)
                            .build();
                    next.active = rosterPage < maxPage;
                    addRenderableWidget(next);
                }
            }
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
                } else if (selectedVillagerId != null) {
                    var selected = roster.stream()
                            .filter(v -> selectedVillagerId.equals(v.villagerId()))
                            .findFirst()
                            .orElse(null);
                    if (selected == null) {
                        selectedVillagerId = null;
                    } else {
                        ParchmentUiKit.drawSectionHeader(gfx, font, selected.name(), contentX, contentY, panelWidth - 32);
                        gfx.drawString(font, "Profession: " + selected.profession() + " (Lv. " + selected.skillLevel() + ")",
                                contentX, contentY + 20, ParchmentUiKit.TEXT_CREAM);
                        gfx.drawString(font, "Tier: " + selected.tier() + "  |  Mood: " + selected.happiness() + "%",
                                contentX, contentY + 36, ParchmentUiKit.TEXT_CREAM);
                        gfx.drawString(font, "Home: " + selected.homeRoom(),
                                contentX, contentY + 52, ParchmentUiKit.TEXT_CREAM);
                        gfx.drawString(font, "Workplace: " + selected.workplaceRoom(),
                                contentX, contentY + 68, ParchmentUiKit.TEXT_CREAM);
                        String traitStr = selected.traits().isEmpty() ? "None" : String.join(", ", selected.traits());
                        gfx.drawString(font, "Traits: " + traitStr,
                                contentX, contentY + 84, ParchmentUiKit.GOLD_BORDER);
                    }
                } else {
                    int maxPage = Math.max(0, (roster.size() - 1) / ROSTER_PAGE_SIZE);
                    rosterPage = Math.min(rosterPage, maxPage);
                    int start = rosterPage * ROSTER_PAGE_SIZE;
                    int end = Math.min(start + ROSTER_PAGE_SIZE, roster.size());
                    for (int i = start; i < end; i++) {
                        int row = i - start;
                        int ry = contentY + row * 14;
                        boolean hovered = mouseX >= contentX && mouseX <= contentX + panelWidth - 32
                                && mouseY >= ry && mouseY < ry + 13;
                        VillageSnapshotPayload.VillagerSummary v = roster.get(i);
                        String line = (hovered ? "> " : "• ") + v.name() + " [" + v.tier() + "] — "
                                + v.profession() + " (" + v.happiness() + "%)";
                        gfx.drawString(font, line, contentX, ry,
                                hovered ? ParchmentUiKit.GOLD_BORDER : ParchmentUiKit.TEXT_CREAM);
                    }
                    if (roster.size() > ROSTER_PAGE_SIZE) {
                        gfx.drawString(font, "Page " + (rosterPage + 1) + "/" + (maxPage + 1),
                                left + 132, top + 200, ParchmentUiKit.TEXT_MUTED);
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
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && activeTab == Tab.ROSTER && selectedVillagerId == null) {
            List<VillageSnapshotPayload.VillagerSummary> roster = ClientVillageSnapshot.getRoster();
            int panelWidth = 340;
            int left = (width - panelWidth) / 2;
            int top = (height - 220) / 2;
            int contentX = left + 16;
            int contentY = top + 30;
            int start = rosterPage * ROSTER_PAGE_SIZE;
            int end = Math.min(start + ROSTER_PAGE_SIZE, roster.size());
            if (mouseX >= contentX && mouseX <= contentX + panelWidth - 32) {
                for (int i = start; i < end; i++) {
                    int ry = contentY + (i - start) * 14;
                    if (mouseY >= ry && mouseY < ry + 13) {
                        selectedVillagerId = roster.get(i).villagerId();
                        rebuildWidgets();
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
