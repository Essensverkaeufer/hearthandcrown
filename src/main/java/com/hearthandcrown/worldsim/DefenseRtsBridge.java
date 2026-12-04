package com.hearthandcrown.worldsim;

import com.hearthandcrown.client.RtsCommandMode;
import com.hearthandcrown.client.RtsSelectionState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = "hearthandcrown", value = Dist.CLIENT)
public final class DefenseRtsBridge {
    private DefenseRtsBridge() {}

    @SubscribeEvent
    public static void addWaypoint(InputEvent.MouseButton.Post event) {
        var client = Minecraft.getInstance();
        if (RtsCommandMode.isActive() && client.screen == null && client.getConnection() != null
                && event.getAction() == GLFW.GLFW_PRESS && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT
                && client.hitResult instanceof BlockHitResult hit && RtsSelectionState.getSelectedVillagerId() != null) {
            var waypoint = hit.getBlockPos().above();
            client.getConnection().sendCommand("hcdefense patrol " + RtsSelectionState.getSelectedVillagerId()
                    + " add " + waypoint.getX() + " " + waypoint.getY() + " " + waypoint.getZ());
        }
    }
}
