package com.hearthandcrown.client;

import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.building.net.AssignVillagerHomePayload;
import com.hearthandcrown.building.net.PlaceBlueprintPayload;
import com.hearthandcrown.building.net.RequestBlueprintMaterialsPayload;
import com.hearthandcrown.client.ui.ClientBlueprintMaterials;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.net.RequestVillageSnapshotPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/**
 * RTS Command Mode: detached overhead camera with free cursor, cursor raycasting,
 * WASD panning, scroll zoom, and clean first-person restoration on exit.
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

    public static final KeyMapping OPEN_LECTERN_KEY = new KeyMapping(
            "key.hearthandcrown.open_lectern",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            "key.categories.hearthandcrown"
    );

    private static final BlueprintManager BLUEPRINT_TOOLBAR = new BlueprintManager();

    private static boolean active = false;
    private static float transitionProgress = 0.0f;
    private static float zoomHeight = 26.0f;
    private static double panX = 0.0;
    private static double panZ = 0.0;
    private static int toolbarIndex = -1;
    private static CameraType savedCameraType = null;
    private static boolean draggingBox = false;
    private static double dragStartX = 0.0;
    private static double dragStartY = 0.0;
    private static double dragEndX = 0.0;
    private static double dragEndY = 0.0;

    private RtsCommandMode() {
    }

    public static boolean isActive() {
        return active;
    }

    public static float getTransitionProgress() {
        return transitionProgress;
    }

    public static float getZoomHeight() {
        return zoomHeight;
    }

    public static boolean isDraggingBox() {
        return draggingBox && Math.hypot(dragEndX - dragStartX, dragEndY - dragStartY) > 6.0;
    }

    public static int[] getDragBoxBounds() {
        int minX = (int) Math.min(dragStartX, dragEndX);
        int minY = (int) Math.min(dragStartY, dragEndY);
        int maxX = (int) Math.max(dragStartX, dragEndX);
        int maxY = (int) Math.max(dragStartY, dragEndY);
        return new int[]{minX, minY, maxX, maxY};
    }

    public static Vec3 computeCameraPosition(Entity entity, float partialTick) {
        double ex = Mth.lerp(partialTick, entity.xo, entity.getX());
        double ey = Mth.lerp(partialTick, entity.yo, entity.getY());
        double ez = Mth.lerp(partialTick, entity.zo, entity.getZ());
        return new Vec3(ex + panX, ey + zoomHeight, ez + panZ - zoomHeight * 0.45);
    }

    public static void toggle() {
        if (active) {
            exit();
        } else {
            enter();
        }
    }

    public static void enter() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || active) {
            return;
        }
        active = true;
        panX = 0.0;
        panZ = 0.0;
        savedCameraType = mc.options.getCameraType();
        if (savedCameraType == CameraType.FIRST_PERSON) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        mc.mouseHandler.releaseMouse();
        HearthClientSounds.playRtsWhoosh(true);
        mc.player.displayClientMessage(Component.translatable("message.hearthandcrown.rts.enabled"), true);
    }

    public static void exit() {
        if (!active) {
            return;
        }
        active = false;
        panX = 0.0;
        panZ = 0.0;
        toolbarIndex = -1;
        BlueprintGhostRenderer.setActiveBlueprint(null);
        ClientBlueprintMaterials.clear();
        RtsSelectionState.clear();

        Minecraft mc = Minecraft.getInstance();
        if (savedCameraType != null) {
            mc.options.setCameraType(savedCameraType);
            savedCameraType = null;
        }
        if (mc.screen == null) {
            mc.mouseHandler.grabMouse();
        }
        if (mc.player != null) {
            HearthClientSounds.playRtsWhoosh(false);
            mc.player.displayClientMessage(Component.translatable("message.hearthandcrown.rts.disabled"), true);
        }
    }

    public static void cycleBlueprintToolbar(int step) {
        var catalog = BLUEPRINT_TOOLBAR.getCatalog();
        if (catalog.isEmpty()) {
            return;
        }
        toolbarIndex = Math.floorMod(toolbarIndex + step, catalog.size());
        var selected = catalog.get(toolbarIndex);
        BlueprintGhostRenderer.setActiveBlueprint(selected);
        PacketDistributor.sendToServer(new RequestBlueprintMaterialsPayload(selected.id()));
    }

    public static void adjustZoom(float delta) {
        zoomHeight = Mth.clamp(zoomHeight + delta, 12.0f, 56.0f);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isDeadOrDying()) {
            if (active) {
                exit();
            }
            transitionProgress = 0.0f;
            return;
        }
        while (TOGGLE_RTS_KEY.consumeClick()) {
            toggle();
        }
        while (OPEN_LEDGER_KEY.consumeClick()) {
            if (mc.screen == null) {
                PacketDistributor.sendToServer(new RequestVillageSnapshotPayload());
                if (active) {
                    exit();
                }
                mc.setScreen(new TownLedgerScreen());
            }
        }
        while (OPEN_LECTERN_KEY.consumeClick()) {
            if (mc.screen == null) {
                if (active) {
                    exit();
                }
                PacketDistributor.sendToServer(new com.hearthandcrown.core.net.RequestRemoteLecternPayload());
            }
        }
        if (active && mc.screen == null) {
            if (mc.mouseHandler.isMouseGrabbed()) {
                mc.mouseHandler.releaseMouse();
            }
            double panSpeed = 0.65 * (zoomHeight / 26.0);
            if (mc.options.keyUp.isDown()) {
                panZ += panSpeed;
            }
            if (mc.options.keyDown.isDown()) {
                panZ -= panSpeed;
            }
            if (mc.options.keyLeft.isDown()) {
                panX += panSpeed;
            }
            if (mc.options.keyRight.isDown()) {
                panX -= panSpeed;
            }
        }
        float target = active ? 1.0f : 0.0f;
        transitionProgress = Mth.lerp(0.22f, transitionProgress, target);
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (!active || event.getAction() != GLFW.GLFW_PRESS || Minecraft.getInstance().screen != null) {
            return;
        }
        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE) {
            if (BlueprintGhostRenderer.getActiveBlueprint() != null) {
                BlueprintGhostRenderer.setActiveBlueprint(null);
            } else {
                exit();
            }
        } else if (event.getKey() == GLFW.GLFW_KEY_R && BlueprintGhostRenderer.getActiveBlueprint() != null) {
            BlueprintGhostRenderer.rotate();
        }
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (active) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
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
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.screen != null) {
            draggingBox = false;
            return;
        }
        double guiX = cursorGuiX(mc);
        double guiY = cursorGuiY(mc);

        var activeBp = BlueprintGhostRenderer.getActiveBlueprint();
        if (activeBp != null) {
            draggingBox = false;
            if (event.getAction() != GLFW.GLFW_PRESS) {
                return;
            }
            if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                if (BlueprintGhostRenderer.isLastValid() && BlueprintGhostRenderer.getLastOrigin() != null) {
                    PacketDistributor.sendToServer(new PlaceBlueprintPayload(
                            activeBp.id(),
                            BlueprintGhostRenderer.getLastOrigin(),
                            BlueprintGhostRenderer.getRotationSteps()
                    ));
                    BlueprintGhostRenderer.setActiveBlueprint(null);
                } else if (mc.player != null) {
                    mc.player.displayClientMessage(
                            Component.literal("Placement blocked (solid blocks or outside village border)"), true);
                }
            } else if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                BlueprintGhostRenderer.setActiveBlueprint(null);
            }
            return;
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (event.getAction() == GLFW.GLFW_PRESS) {
                draggingBox = true;
                dragStartX = guiX;
                dragStartY = guiY;
                dragEndX = guiX;
                dragEndY = guiY;
            } else if (event.getAction() == GLFW.GLFW_RELEASE && draggingBox) {
                draggingBox = false;
                dragEndX = guiX;
                dragEndY = guiY;
                if (Math.hypot(dragEndX - dragStartX, dragEndY - dragStartY) > 6.0) {
                    RtsSelectionState.selectVillagers(
                            RtsRaycast.selectVillagersInScreenRect(dragStartX, dragStartY, dragEndX, dragEndY));
                    return;
                }
                HitResult hit = RtsRaycast.raycastCursor(128.0);
                if (hit == null) {
                    return;
                }
                boolean shift = net.minecraft.client.gui.screens.Screen.hasShiftDown();
                if (hit.getType() == HitResult.Type.ENTITY && hit instanceof EntityHitResult ehr) {
                    if (shift) {
                        RtsSelectionState.toggleVillager(ehr.getEntity().getUUID());
                    } else {
                        RtsSelectionState.selectVillager(ehr.getEntity().getUUID());
                    }
                } else if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bhr && !shift) {
                    RtsSelectionState.selectVillager(null);
                    RtsSelectionState.selectPos(bhr.getBlockPos());
                }
            }
            return;
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && event.getAction() == GLFW.GLFW_PRESS) {
            HitResult hit = RtsRaycast.raycastCursor(128.0);
            if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bhr) {
                int count = RtsSelectionState.getSelectedCount();
                if (count > 1 && mc.getConnection() != null) {
                    var wp = bhr.getBlockPos().above();
                    RtsSelectionState.setPatrolWaypoint(wp);
                    for (var id : RtsSelectionState.getSelectedVillagerIds()) {
                        mc.getConnection().sendCommand("hcdefense patrol " + id
                                + " add " + wp.getX() + " " + wp.getY() + " " + wp.getZ());
                    }
                } else if (count == 1 && RtsSelectionState.getSelectedVillagerId() != null) {
                    PacketDistributor.sendToServer(new AssignVillagerHomePayload(
                            RtsSelectionState.getSelectedVillagerId(), bhr.getBlockPos()));
                } else {
                    RtsSelectionState.setPatrolWaypoint(bhr.getBlockPos().above());
                }
            }
        }
    }

    public static void updateDragCursor() {
        if (draggingBox) {
            Minecraft mc = Minecraft.getInstance();
            dragEndX = cursorGuiX(mc);
            dragEndY = cursorGuiY(mc);
        }
    }

    private static double cursorGuiX(Minecraft mc) {
        int sw = Math.max(1, mc.getWindow().getScreenWidth());
        return mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / sw;
    }

    private static double cursorGuiY(Minecraft mc) {
        int sh = Math.max(1, mc.getWindow().getScreenHeight());
        return mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / sh;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        exit();
        transitionProgress = 0.0f;
        BlueprintManager.clearClientCatalog();
    }

    @EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_RTS_KEY);
            event.register(OPEN_LEDGER_KEY);
            event.register(OPEN_LECTERN_KEY);
        }
    }
}
