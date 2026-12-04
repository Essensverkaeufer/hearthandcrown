package com.hearthandcrown.client;

import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.net.RequestVillageSnapshotPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.glfw.GLFW;

/**
 * RTS Command Mode: smooth transition to a top-down planning camera for selecting villagers/buildings,
 * assigning jobs/homes/patrols, and stamping blueprints.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class RtsCommandMode {
    public static final KeyMapping TOGGLE_RTS_KEY = new KeyMapping(
            "key.hearthandcrown.toggle_rts",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.hearthandcrown"
    );

    public static final KeyMapping OPEN_LEDGER_KEY = new KeyMapping(
            "key.hearthandcrown.open_ledger",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.hearthandcrown"
    );

    private static final BlueprintManager BLUEPRINT_TOOLBAR = new BlueprintManager();

    private static boolean active = false;
    private static float transitionProgress = 0.0f;
    private static float zoomHeight = 26.0f;
    private static int toolbarIndex = -1;

    private RtsCommandMode() {
    }

    public static boolean isActive() {
        return active;
    }

    public static float getZoomHeight() {
        return zoomHeight;
    }

    public static void toggle() {
        active = !active;
        if (!active) {
            BlueprintGhostRenderer.setActiveBlueprint(null);
            RtsSelectionState.clear();
            toolbarIndex = -1;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.translatable(active
                            ? "message.hearthandcrown.rts.enabled"
                            : "message.hearthandcrown.rts.disabled"),
                    true);
        }
    }

    public static void cycleBlueprintToolbar(int step) {
        var catalog = BLUEPRINT_TOOLBAR.getCatalog();
        if (catalog.isEmpty()) {
            return;
        }
        toolbarIndex = Math.floorMod(toolbarIndex + step, catalog.size());
        BlueprintGhostRenderer.setActiveBlueprint(catalog.get(toolbarIndex));
    }

    public static void adjustZoom(float delta) {
        zoomHeight = Mth.clamp(zoomHeight + delta, 12.0f, 56.0f);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            active = false;
            transitionProgress = 0.0f;
            return;
        }
        while (TOGGLE_RTS_KEY.consumeClick()) {
            toggle();
        }
        while (OPEN_LEDGER_KEY.consumeClick()) {
            if (mc.screen == null) {
                PacketDistributor.sendToServer(new RequestVillageSnapshotPayload());
                mc.setScreen(new TownLedgerScreen());
            }
        }
        float target = active ? 1.0f : 0.0f;
        transitionProgress = Mth.lerp(0.18f, transitionProgress, target);
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!active || Minecraft.getInstance().screen != null) {
            return;
        }
        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.isShiftKeyDown()) {
            cycleBlueprintToolbar(event.getScrollDeltaY() > 0 ? 1 : -1);
        } else {
            adjustZoom((float) (-event.getScrollDeltaY() * 2.5f));
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!active || event.getAction() != GLFW.GLFW_PRESS || Minecraft.getInstance().screen != null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = mc.hitResult;
        if (hit == null) {
            return;
        }
        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (hit.getType() == HitResult.Type.ENTITY && hit instanceof EntityHitResult ehr) {
                RtsSelectionState.selectVillager(ehr.getEntity().getUUID());
            } else if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bhr) {
                RtsSelectionState.selectPos(bhr.getBlockPos());
            }
        } else if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bhr) {
                RtsSelectionState.setPatrolWaypoint(bhr.getBlockPos().above());
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (transitionProgress <= 0.01f) {
            return;
        }
        float blendedPitch = Mth.lerp(transitionProgress, event.getPitch(), 62.0f);
        event.setPitch(blendedPitch);
    }

    @EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_RTS_KEY);
            event.register(OPEN_LEDGER_KEY);
        }
    }
}
