package com.hearthandcrown.villager.client;

import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.client.ui.ParchmentUiKit;
import com.hearthandcrown.villager.bond.PlayerOrder;
import com.hearthandcrown.villager.net.DialogueAction;
import com.hearthandcrown.villager.net.DialogueSnapshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;

/** Parchment-style dialogue with a TownVillager (#23). All state comes from {@link DialogueSnapshot}. */
public final class DialogueScreen extends Screen {

    private static final int W = 280;
    private static final int H = 214;
    private static final int BTN_W = 128;
    private static final int BTN_H = 20;

    private DialogueSnapshot data;
    private boolean jobsPage;
    private int left;
    private int top;

    public DialogueScreen(DialogueSnapshot data) {
        super(Component.literal(data.name()));
        this.data = data;
    }

    public int entityId() {
        return data.entityId();
    }

    /** New snapshot from the server (after an action): keep the page, rebuild buttons. */
    public void update(DialogueSnapshot snapshot) {
        this.data = snapshot;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (jobsPage) initJobs();
        else initMain();
    }

    private void initMain() {
        int c1 = left + 10;
        int c2 = left + W - 10 - BTN_W;
        int y = top + 110;

        Button chat = button(c1, y, "chat", DialogueAction.Kind.CHAT, true);
        if (data.chattedToday()) chat.setTooltip(Tooltip.create(tr("button.chat.done")));

        ItemStack held = minecraft != null && minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
        boolean wearable = com.hearthandcrown.villager.bond.Customization.slotFor(held) != null;
        Button gift;
        if (wearable) {
            // Armor, tools and weapons are handed over to wear, not as gifts (#24).
            gift = addRenderableWidget(Button.builder(tr("button.equip", held.getHoverName()),
                    b -> send(DialogueAction.Kind.EQUIP, 0)).bounds(c2, y, BTN_W, BTN_H).build());
            gift.active = data.canCommand();
            gift.setTooltip(Tooltip.create(tr(data.canCommand() ? "button.equip.tip" : "button.command.locked")));
        } else {
            gift = addRenderableWidget(Button.builder(
                            held.isEmpty() ? tr("button.gift") : tr("button.gift.item", held.getHoverName()),
                            b -> send(DialogueAction.Kind.GIFT, 0))
                    .bounds(c2, y, BTN_W, BTN_H).build());
            gift.active = !held.isEmpty() && !data.giftedToday();
            gift.setTooltip(Tooltip.create(tr(data.giftedToday() ? "button.gift.done" : held.isEmpty() ? "button.gift.hint" : "button.gift.tip")));
        }

        y += BTN_H + 2;
        boolean following = data.order() == PlayerOrder.FOLLOW.ordinal();
        boolean guarding = data.order() == PlayerOrder.GUARD.ordinal();
        Button follow = button(c1, y, following ? "release.follow" : "follow",
                following ? DialogueAction.Kind.RELEASE : DialogueAction.Kind.FOLLOW, data.canCommand());
        Button guard = button(c2, y, guarding ? "release.guard" : "guard",
                guarding ? DialogueAction.Kind.RELEASE : DialogueAction.Kind.GUARD, data.canCommand());
        if (!data.canCommand()) {
            follow.setTooltip(Tooltip.create(tr("button.command.locked")));
            guard.setTooltip(Tooltip.create(tr("button.command.locked")));
        }

        y += BTN_H + 2;
        Button jobs = addRenderableWidget(Button.builder(tr("button.assign"), b -> {
            jobsPage = true;
            rebuildWidgets();
        }).bounds(c1, y, BTN_W, BTN_H).build());
        jobs.active = data.canAssign();
        if (!data.canAssign()) jobs.setTooltip(Tooltip.create(tr("button.assign.locked")));

        switch (data.questState()) {
            case FETCH -> button(c2, y, "quest.turn_in", DialogueAction.Kind.TURN_IN, true);
            case DELIVER -> button(c2, y, "quest.apology", DialogueAction.Kind.APOLOGY, true);
            default -> {
                if (data.canMoveIn()) button(c2, y, "move_in", DialogueAction.Kind.MOVE_IN, true);
                else button(c2, y, "quest.none", DialogueAction.Kind.TURN_IN, false);
            }
        }

        y += BTN_H + 6;
        if (data.canTrade()) {
            addRenderableWidget(Button.builder(tr("button.trade"), b -> send(DialogueAction.Kind.TRADE, 0))
                    .bounds(c1, y, BTN_W, BTN_H).build());
            addRenderableWidget(Button.builder(tr("button.goodbye"), b -> onClose())
                    .bounds(c2, y, BTN_W, BTN_H).build());
        } else {
            addRenderableWidget(Button.builder(tr("button.goodbye"), b -> onClose())
                    .bounds(left + (W - 100) / 2, y, 100, BTN_H).build());
        }
    }

    private void initJobs() {
        ProfessionType[] jobs = ProfessionType.values();
        int cols = 3;
        int bw = (W - 20 - (cols - 1) * 4) / cols;
        for (int i = 0; i < jobs.length; i++) {
            ProfessionType job = jobs[i];
            int x = left + 10 + (i % cols) * (bw + 4);
            int y = top + 40 + (i / cols) * 20;
            Button b = addRenderableWidget(Button.builder(professionName(job.ordinal()), btn -> {
                jobsPage = false;
                send(DialogueAction.Kind.ASSIGN, job.ordinal());
            }).bounds(x, y, bw, 18).build());
            b.active = job.ordinal() != data.profession();
        }
        addRenderableWidget(Button.builder(tr("button.back"), b -> {
            jobsPage = false;
            rebuildWidgets();
        }).bounds(left + (W - 100) / 2, top + H - 28, 100, BTN_H).build());
    }

    private Button button(int x, int y, String key, DialogueAction.Kind kind, boolean active) {
        Button b = addRenderableWidget(Button.builder(tr("button." + key), btn -> send(kind, 0))
                .bounds(x, y, BTN_W, BTN_H).build());
        b.active = active;
        return b;
    }

    private void send(DialogueAction.Kind kind, int arg) {
        PacketDistributor.sendToServer(new DialogueAction(data.entityId(), kind, arg));
    }

    @Override
    public void renderBackground(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gfx, mouseX, mouseY, partialTick);
        ParchmentUiKit.drawParchmentPanel(gfx, left, top, W, H);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        int x = left + 10;
        gfx.drawString(font, data.name(), x, top + 9, ParchmentUiKit.GOLD_BORDER);
        Component sub = Component.empty().append(professionName(data.profession())).append(" · ")
                .append(tierName(data.tier())).append(" · ").append(tr("mood", data.mood()));
        gfx.drawString(font, sub, x, top + 21, ParchmentUiKit.TEXT_MUTED);

        if (jobsPage) {
            ParchmentUiKit.drawSectionHeader(gfx, font, tr("assign.title").getString(), x, top + 25 + 2, W - 20);
            return;
        }

        // bond bar
        int barX = left + W - 10 - 90;
        Component bondLabel = tr("bond." + data.bondTier());
        gfx.drawString(font, bondLabel, barX + 90 - font.width(bondLabel), top + 9, ParchmentUiKit.TEXT_CREAM);
        gfx.fill(barX, top + 21, barX + 90, top + 27, 0xFF3A322A);
        int fill = Math.max(0, Math.min(90, Math.round(data.bond() * 0.9f)));
        gfx.fill(barX, top + 21, barX + fill, top + 27, data.bond() < 0 ? ParchmentUiKit.TEXT_ALERT : 0xFFC2463E);
        gfx.renderOutline(barX, top + 21, 90, 6, ParchmentUiKit.STONE_BORDER);

        // speech
        int boxY = top + 36;
        gfx.fill(x, boxY, left + W - 10, boxY + 46, 0x66000000);
        gfx.renderOutline(x, boxY, W - 20, 46, ParchmentUiKit.STONE_BORDER);
        List<FormattedCharSequence> lines = font.split(Component.literal("“").append(data.line()).append("”"), W - 32);
        for (int i = 0; i < Math.min(4, lines.size()); i++) {
            gfx.drawString(font, lines.get(i), x + 6, boxY + 5 + i * 10, ParchmentUiKit.TEXT_CREAM);
        }

        // favor
        if (data.questState() != DialogueSnapshot.QuestState.NONE) {
            List<FormattedCharSequence> q = font.split(Component.literal("✦ ").append(data.questText()), W - 20);
            for (int i = 0; i < Math.min(2, q.size()); i++) {
                gfx.drawString(font, q.get(i), x, top + 87 + i * 10, ParchmentUiKit.GOLD_BORDER);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("screen.hearthandcrown.dialogue." + key, args);
    }

    static Component professionName(int ordinal) {
        ProfessionType[] all = ProfessionType.values();
        ProfessionType job = ordinal >= 0 && ordinal < all.length ? all[ordinal] : ProfessionType.UNEMPLOYED;
        return Component.translatable("profession.hearthandcrown." + job.name().toLowerCase(Locale.ROOT));
    }

    static Component tierName(int ordinal) {
        CitizenTier[] all = CitizenTier.values();
        CitizenTier tier = ordinal >= 0 && ordinal < all.length ? all[ordinal] : CitizenTier.PEASANT;
        return Component.translatable("tier.hearthandcrown." + tier.name().toLowerCase(Locale.ROOT));
    }
}
