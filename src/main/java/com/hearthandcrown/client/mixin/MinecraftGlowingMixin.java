package com.hearthandcrown.client.mixin;

import com.hearthandcrown.client.RtsCommandMode;
import com.hearthandcrown.client.RtsSelectionState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Highlights the currently selected villager with a glowing outline while RTS Command Mode is active.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftGlowingMixin {

    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    private void hearthandcrown$glowSelectedVillager(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()
                && RtsCommandMode.isActive()
                && entity.getUUID().equals(RtsSelectionState.getSelectedVillagerId())) {
            cir.setReturnValue(true);
        }
    }
}
