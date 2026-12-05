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
        } else if (activeTab == Tab.BLUEPRINTS) {
            var sites = ClientVillageSnapshot.getConstructionSites();
            UUID vid = ClientVillageSnapshot.getActiveVillageId();
            if (vid != null) {
                int maxSites = Math.min(3, sites.size());
                for (int i = 0; i < maxSites; i++) {
                    var site = sites.get(i);
                    addRenderableWidget(Button.builder(Component.literal("Cancel"), btn ->
                                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                                            new com.hearthandcrown.building.net.CancelBlueprintSitePayload(vid, site.siteId())))
                            .bounds(left + panelWidth - 64, top + 30 + i * 24, 52, 16)
                            .build());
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
                if (!ClientVillageSnapshot.getBanner().isEmpty()) {
                    gfx.renderItem(ClientVillageSnapshot.getBanner(), contentX + panelWidth - 52, contentY + 20);
                }
                gfx.drawString(font, "Population: " + ClientVillageSnapshot.getPopulation(), contentX, contentY + 18, ParchmentUiKit.TEXT_CREAM);
                gfx.drawString(font, "Season: " + VillageHudOverlay.formatSeason(ClientVillageSnapshot.getSeason()),
                        contentX + 165, contentY + 18, VillageHudOverlay.seasonColor(ClientVillageSnapshot.getSeason()));
                gfx.drawString(font, "Average Happiness: " + ClientVillageSnapshot.getHappinessPercent() + "%", contentX, contentY + 32, ParchmentUiKit.TEXT_CREAM);
                gfx.drawString(font, "Treasury: " + ClientVillageSnapshot.getTreasuryEmeralds() + " Emeralds", contentX, contentY + 46, ParchmentUiKit.TEXT_CREAM);
                gfx.drawString(font, "[V] RTS Mode  |  Shift+Scroll Blueprints", contentX, contentY + 64, ParchmentUiKit.TEXT_MUTED);
                drawHistoryChart(gfx, contentX, contentY + 80, panelWidth - 32, 68);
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
                var econ = ClientVillageSnapshot.getEconomy();
                ParchmentUiKit.drawSectionHeader(gfx, font, "Taxes, Stock & Needs", contentX, contentY, panelWidth - 32);
                String lastDay = econ.lastTaxDay() >= 0 ? ("Day " + econ.lastTaxDay()) : "Never";
                gfx.drawString(font,
                        "Treasury: " + ClientVillageSnapshot.getTreasuryEmeralds() + " Em  |  Daily Tax: +"
                                + econ.expectedDailyTax() + " Em",
                        contentX, contentY + 18, ParchmentUiKit.TEXT_CREAM);
                gfx.drawString(font, "Last Tax: " + econ.lastTaxIncome() + " Em (" + lastDay + ")",
                        contentX, contentY + 32, ParchmentUiKit.TEXT_MUTED);

                gfx.drawString(font, "Top Stock:", contentX, contentY + 50, ParchmentUiKit.GOLD_BORDER);
                if (econ.topStock().isEmpty()) {
                    gfx.drawString(font, "Empty", contentX + 64, contentY + 50, ParchmentUiKit.TEXT_MUTED);
                } else {
                    int sx = contentX + 62;
                    int shown = Math.min(5, econ.topStock().size());
                    for (int i = 0; i < shown; i++) {
                        var st = econ.topStock().get(i);
                        gfx.renderItem(st, sx + i * 44, contentY + 45);
                        gfx.drawString(font, "x" + st.getCount(), sx + i * 44 + 17, contentY + 50, ParchmentUiKit.TEXT_CREAM);
                    }
                }

                String unmetLine = formatCounts(econ.unmetNeedsByTier(), "All needs met");
                gfx.drawString(font, "Unmet Needs: " + unmetLine, contentX, contentY + 72, ParchmentUiKit.TEXT_CREAM);

                String workersLine = formatCounts(econ.workersByWorkshop(), "No assigned workers");
                gfx.drawString(font, "Workshops: " + workersLine, contentX, contentY + 88, ParchmentUiKit.TEXT_CREAM);
            }
            case BLUEPRINTS -> {
                var sites = ClientVillageSnapshot.getConstructionSites();
                int yOff = 0;
                if (!sites.isEmpty()) {
                    int maxSites = Math.min(3, sites.size());
                    for (int i = 0; i < maxSites; i++) {
                        var site = sites.get(i);
                        int sy = contentY + i * 24;
                        gfx.drawString(font, site.name() + ": " + site.percent() + "%",
                                contentX, sy, ParchmentUiKit.GOLD_BORDER);
                        String miss = site.missingSummary().isEmpty() ? "Ready" : ("Missing: " + site.missingSummary());
                        gfx.drawString(font, miss, contentX + 6, sy + 10, ParchmentUiKit.TEXT_MUTED);
                    }
                    yOff = maxSites * 24 + 6;
                }
                List<BlueprintManager.BlueprintDefinition> list = blueprintManager.getCatalog();
                int maxRows = Math.max(1, (160 - yOff) / 14);
                int maxShow = Math.min(maxRows, list.size());
                for (int i = 0; i < maxShow; i++) {
                    BlueprintManager.BlueprintDefinition bp = list.get(i);
                    gfx.drawString(font,
                            "• " + bp.displayName() + " (T" + bp.tier() + " · " + bp.width() + "x" + bp.depth() + ")",
                            contentX, contentY + yOff + i * 14, ParchmentUiKit.TEXT_CREAM);
                }
            }
            case TRADE -> {
                var routes = ClientVillageSnapshot.getTradeRoutes();
                var expeditions = ClientVillageSnapshot.getExpeditions();
                var legacyTrades = ClientVillageSnapshot.getTradeSummaries();
                long nowTick = this.minecraft != null && this.minecraft.level != null
                        ? this.minecraft.level.getGameTime() : 0L;

                if (routes.isEmpty() && expeditions.isEmpty() && legacyTrades.isEmpty()) {
                    ParchmentUiKit.drawSectionHeader(gfx, font, "Trade Routes & Expeditions", contentX, contentY, panelWidth - 32);
                    gfx.drawString(font, "No active trade routes or expeditions.", contentX, contentY + 18, ParchmentUiKit.TEXT_CREAM);
                    gfx.drawString(font, "Build a Market & Town Hall to unlock neighbor trade.", contentX, contentY + 34, ParchmentUiKit.TEXT_MUTED);
                } else {
                    int y = contentY;
                    ParchmentUiKit.drawSectionHeader(gfx, font, "Trade Routes", contentX, y, panelWidth - 32);
                    y += 16;
                    if (routes.isEmpty()) {
                        gfx.drawString(font, "No active trade routes.", contentX, y, ParchmentUiKit.TEXT_MUTED);
                        y += 14;
                    } else {
                        int maxRoutes = Math.min(4, routes.size());
                        for (int i = 0; i < maxRoutes; i++) {
                            var r = routes.get(i);
                            String dir = r.importing() ? "Import" : "Export";
                            String line = String.format("%s %s: %dx %s (%d Em) - %s",
                                    dir, r.partnerName(), r.amount(), r.item().getPath(),
                                    r.price(), formatTicksRemaining(r.nextCaravan(), nowTick));
                            gfx.drawString(font, line, contentX, y, ParchmentUiKit.TEXT_CREAM);
                            y += 13;
                        }
                    }

                    y += 6;
                    ParchmentUiKit.drawSectionHeader(gfx, font, "Expeditions", contentX, y, panelWidth - 32);
                    y += 16;
                    if (expeditions.isEmpty()) {
                        gfx.drawString(font, "No active expeditions.", contentX, y, ParchmentUiKit.TEXT_MUTED);
                    } else {
                        int maxExp = Math.min(4, expeditions.size());
                        for (int i = 0; i < maxExp; i++) {
                            var e = expeditions.get(i);
                            String status = e.returned() ? "Returned" : formatTicksRemaining(e.arrival(), nowTick);
                            String line = String.format("%s (Party: %d) - %s",
                                    e.destination(), e.partySize(), status);
                            gfx.drawString(font, line, contentX, y, ParchmentUiKit.TEXT_CREAM);
                            y += 13;
                        }
                    }
                }
            }
        }
    }

    private static String formatTicksRemaining(long targetTick, long currentTick) {
        long rem = Math.max(0L, targetTick - currentTick);
        if (rem == 0L) {
            return "Due now";
        }
        if (rem >= 24_000L) {
            return (rem / 24_000L) + "d";
        }
        return Math.max(1L, rem / 1_200L) + "m";
    }

    private static String formatCounts(java.util.Map<String, Integer> map, String emptyText) {
        if (map.isEmpty()) {
            return emptyText;
        }
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (var entry : map.entrySet()) {
            if (entry.getValue() <= 0) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(", ");
            }
            sb.append(entry.getKey()).append(": ").append(entry.getValue());
            if (++shown >= 3) {
                break;
            }
        }
        return sb.isEmpty() ? emptyText : sb.toString();
    }

    private void drawHistoryChart(GuiGraphics gfx, int x, int y, int w, int h) {
        gfx.fill(x, y, x + w, y + h, 0x441B130B);
        gfx.renderOutline(x, y, w, h, ParchmentUiKit.GOLD_BORDER);
        gfx.drawString(font, "30-Day Trend (Pop: Gold | Mood: Green)", x + 4, y + 3, ParchmentUiKit.TEXT_MUTED);

        var hist = ClientVillageSnapshot.getHistory();
        if (hist.size() < 2) {
            gfx.drawString(font, "Collecting daily history...", x + 4, y + 26, ParchmentUiKit.TEXT_MUTED);
            return;
        }
        int plotX = x + 6;
        int plotY = y + 15;
        int plotW = w - 12;
        int plotH = h - 20;
        int maxPop = Math.max(1, hist.stream().mapToInt(VillageSnapshotPayload.HistoryPoint::population).max().orElse(1));
        int n = hist.size();
        for (int i = 0; i < n - 1; i++) {
            var a = hist.get(i);
            var b = hist.get(i + 1);
            int x1 = plotX + (i * plotW) / (n - 1);
            int x2 = plotX + ((i + 1) * plotW) / (n - 1);
            int popY1 = plotY + plotH - (a.population() * plotH) / maxPop;
            int popY2 = plotY + plotH - (b.population() * plotH) / maxPop;
            int moodY1 = plotY + plotH - (Math.clamp(a.avgMood(), 0, 100) * plotH) / 100;
            int moodY2 = plotY + plotH - (Math.clamp(b.avgMood(), 0, 100) * plotH) / 100;
            drawChartSegment(gfx, x1, popY1, x2, popY2, ParchmentUiKit.GOLD_BORDER);
            drawChartSegment(gfx, x1, moodY1, x2, moodY2, 0xFF55E070);
        }
    }

    private static void drawChartSegment(GuiGraphics gfx, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(1, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)));
        for (int s = 0; s <= steps; s++) {
            int px = x1 + ((x2 - x1) * s) / steps;
            int py = y1 + ((y2 - y1) * s) / steps;
            gfx.fill(px, py, px + 2, py + 2, color);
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
