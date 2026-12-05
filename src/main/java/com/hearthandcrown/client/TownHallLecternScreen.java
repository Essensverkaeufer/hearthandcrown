package com.hearthandcrown.client;

import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.client.ui.ParchmentUiKit;
import com.hearthandcrown.core.net.LecternActionPayload;
import com.hearthandcrown.core.net.LecternSnapshotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/**
 * Parchment Town Hall Lectern screen: rename village, deposit/withdraw emeralds, manage members.
 */
public class TownHallLecternScreen extends Screen {
    private LecternSnapshotPayload snapshot;
    private EditBox nameBox;

    public TownHallLecternScreen(LecternSnapshotPayload snapshot) {
        super(Component.translatable("block.hearthandcrown.town_hall_lectern"));
        this.snapshot = snapshot;
    }

    public static void openOrUpdate(LecternSnapshotPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TownHallLecternScreen existing) {
            existing.snapshot = payload;
            existing.rebuildWidgets();
        } else {
            HearthClientSounds.playPageTurn();
            mc.setScreen(new TownHallLecternScreen(payload));
        }
    }

    private int panelHeight() {
        return (snapshot.isOwner() && !snapshot.pendingRequests().isEmpty()) ? 256 : 220;
    }

    @Override
    protected void init() {
        int panelW = 320;
        int panelH = panelHeight();
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;

        nameBox = new EditBox(font, left + 16, top + 30, 200, 18, Component.literal("Village Name"));
        nameBox.setMaxLength(48);
        nameBox.setValue(snapshot.villageName());
        nameBox.setEditable(snapshot.isOwner());
        addRenderableWidget(nameBox);

        Button renameBtn = Button.builder(Component.literal("Rename"), btn ->
                        sendAction(LecternActionPayload.ActionKind.RENAME, nameBox.getValue(), null))
                .bounds(left + 222, top + 29, 82, 20)
                .build();
        renameBtn.active = snapshot.isOwner();
        addRenderableWidget(renameBtn);

        // Treasury buttons
        boolean canManage = snapshot.isOwner() || snapshot.isOfficer();
        int ty = top + 72;
        addTreasuryBtn("+1 Em", LecternActionPayload.ActionKind.DEPOSIT_1, left + 16, ty, snapshot.isMember());
        addTreasuryBtn("+16 Em", LecternActionPayload.ActionKind.DEPOSIT_16, left + 88, ty, snapshot.isMember());
        addTreasuryBtn("-1 Em", LecternActionPayload.ActionKind.WITHDRAW_1, left + 160, ty, canManage);
        addTreasuryBtn("-16 Em", LecternActionPayload.ActionKind.WITHDRAW_16, left + 232, ty, canManage);

        // Invite nearest
        String inviteLabel = snapshot.nearestCandidateName().isEmpty()
                ? "No Player Nearby"
                : "Invite: " + snapshot.nearestCandidateName();
        Button inviteBtn = Button.builder(Component.literal(inviteLabel), btn ->
                        sendAction(LecternActionPayload.ActionKind.INVITE_NEAREST, "", null))
                .bounds(left + 16, top + 102, 180, 20)
                .build();
        inviteBtn.active = canManage && !snapshot.nearestCandidateName().isEmpty();
        addRenderableWidget(inviteBtn);

        boolean canExpand = canManage
                && snapshot.radius() < snapshot.maxRadius()
                && snapshot.treasuryEmeralds() >= snapshot.upgradeCost();
        String expandLabel = snapshot.radius() >= snapshot.maxRadius()
                ? "Max Radius"
                : "Expand (" + snapshot.upgradeCost() + " Em)";
        Button expandBtn = Button.builder(Component.literal(expandLabel), btn ->
                        sendAction(LecternActionPayload.ActionKind.EXPAND_RADIUS, "", null))
                .bounds(left + 202, top + 102, 102, 20)
                .build();
        expandBtn.active = canExpand;
        addRenderableWidget(expandBtn);

        // Member promote/demote & kick buttons (up to 3 shown if join requests present, else 4)
        int maxMembers = (canManage && !snapshot.pendingRequests().isEmpty()) ? 3 : 4;
        int my = top + 132;
        int shown = 0;
        for (LecternSnapshotPayload.MemberInfo m : snapshot.members()) {
            if (shown >= maxMembers) {
                break;
            }
            if (snapshot.isOwner() && !m.owner()) {
                String roleLabel = m.officer() ? "Demote" : "Promote";
                LecternActionPayload.ActionKind roleAction = m.officer()
                        ? LecternActionPayload.ActionKind.DEMOTE_OFFICER
                        : LecternActionPayload.ActionKind.PROMOTE_OFFICER;
                addRenderableWidget(Button.builder(Component.literal(roleLabel), btn ->
                                sendAction(roleAction, "", m.playerId()))
                        .bounds(left + 190, my + shown * 16, 50, 14)
                        .build());
                addRenderableWidget(Button.builder(Component.literal("Kick"), btn ->
                                sendAction(LecternActionPayload.ActionKind.KICK, "", m.playerId()))
                        .bounds(left + 244, my + shown * 16, 60, 14)
                        .build());
            }
            shown++;
        }

        if (canManage && !snapshot.pendingRequests().isEmpty()) {
            int ry = top + 190;
            int reqShown = 0;
            for (LecternSnapshotPayload.JoinRequestInfo r : snapshot.pendingRequests()) {
                if (reqShown >= 2) {
                    break;
                }
                int rowY = ry + reqShown * 16;
                addRenderableWidget(Button.builder(Component.literal("Accept"), btn ->
                                sendAction(LecternActionPayload.ActionKind.ACCEPT_JOIN, "", r.playerId()))
                        .bounds(left + 190, rowY, 54, 14)
                        .build());
                addRenderableWidget(Button.builder(Component.literal("Deny"), btn ->
                                sendAction(LecternActionPayload.ActionKind.DENY_JOIN, "", r.playerId()))
                        .bounds(left + 248, rowY, 56, 14)
                        .build());
                reqShown++;
            }
        }

        Button visitorBtn = Button.builder(
                        Component.literal(snapshot.visitorAccessAllowed() ? "Visitors: Open" : "Visitors: Locked"),
                        btn -> sendAction(LecternActionPayload.ActionKind.TOGGLE_VISITOR_ACCESS, "", null))
                .bounds(left + 16, top + panelH - 28, 118, 20)
                .build();
        visitorBtn.active = canManage;
        addRenderableWidget(visitorBtn);

        addRenderableWidget(Button.builder(Component.literal("Close"), btn -> onClose())
                .bounds(left + panelW - 72, top + panelH - 28, 56, 20)
                .build());
    }

    private void addTreasuryBtn(String label, LecternActionPayload.ActionKind kind, int x, int y, boolean active) {
        Button btn = Button.builder(Component.literal(label), b -> sendAction(kind, "", null))
                .bounds(x, y, 66, 20)
                .build();
        btn.active = active;
        addRenderableWidget(btn);
    }

    private void sendAction(LecternActionPayload.ActionKind kind, String text, UUID target) {
        PacketDistributor.sendToServer(new LecternActionPayload(
                snapshot.villageId(), snapshot.lecternPos(), kind, text, target));
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        renderBackground(gfx, mouseX, mouseY, partialTick);
        int panelW = 320;
        int panelH = panelHeight();
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;

        ParchmentUiKit.drawParchmentPanel(gfx, left, top, panelW, panelH);
        if (!ClientVillageSnapshot.getBanner().isEmpty()) {
            gfx.renderItem(ClientVillageSnapshot.getBanner(), left + 16, top + 6);
        }
        gfx.drawCenteredString(font, title, width / 2, top + 10, ParchmentUiKit.GOLD_BORDER);

        gfx.drawString(font, "Treasury: " + snapshot.treasuryEmeralds() + " Em",
                left + 16, top + 58, ParchmentUiKit.TEXT_CREAM);
        gfx.drawString(font, "Radius: " + snapshot.radius() + " / " + snapshot.maxRadius() + "m",
                left + 170, top + 58, ParchmentUiKit.TEXT_CREAM);

        boolean canManage = snapshot.isOwner() || snapshot.isOfficer();
        int maxMembers = (canManage && !snapshot.pendingRequests().isEmpty()) ? 3 : 4;
        int my = top + 134;
        int shown = 0;
        for (LecternSnapshotPayload.MemberInfo m : snapshot.members()) {
            if (shown >= maxMembers) {
                break;
            }
            String role = m.owner() ? " (Owner)" : (m.officer() ? " (Officer)" : " (Member)");
            gfx.drawString(font, "• " + m.name() + role, left + 16, my + shown * 16, ParchmentUiKit.TEXT_CREAM);
            shown++;
        }

        if (canManage && !snapshot.pendingRequests().isEmpty()) {
            gfx.drawString(font, "Join Requests:", left + 16, top + 178, ParchmentUiKit.GOLD_BORDER);
            int ry = top + 192;
            int reqShown = 0;
            for (LecternSnapshotPayload.JoinRequestInfo r : snapshot.pendingRequests()) {
                if (reqShown >= 2) {
                    break;
                }
                gfx.drawString(font, "• " + r.name(), left + 16, ry + reqShown * 16, ParchmentUiKit.TEXT_CREAM);
                reqShown++;
            }
        }

        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
