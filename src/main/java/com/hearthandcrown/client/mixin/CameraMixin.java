package com.hearthandcrown.client.mixin;

import com.hearthandcrown.client.RtsCommandMode;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lifts and detaches the camera into an overhead RTS view when {@link RtsCommandMode} is active.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    private float xRot;

    @Shadow
    private float yRot;

    @Shadow
    public abstract Vec3 getPosition();

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void hearthandcrown$rtsCameraSetup(BlockGetter level, Entity entity, boolean detached,
                                               boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        float progress = RtsCommandMode.getTransitionProgress();
        if (progress <= 0.01f || entity == null) {
            return;
        }
        this.detached = true;
        Vec3 base = this.getPosition();
        Vec3 target = RtsCommandMode.computeCameraPosition(entity, partialTick);
        Vec3 pos = base.lerp(target, progress);
        this.setPosition(pos.x, pos.y, pos.z);
        float targetYaw = 0.0f;
        float pitch = Mth.lerp(progress, this.xRot, 62.0f);
        float yaw = Mth.rotLerp(progress, this.yRot, targetYaw);
        this.setRotation(yaw, pitch);
    }
}
