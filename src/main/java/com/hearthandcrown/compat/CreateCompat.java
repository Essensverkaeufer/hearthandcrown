package com.hearthandcrown.compat;

import com.hearthandcrown.api.model.RoomType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Optional soft-hook for Create rotational power: nearby running Create kinetic blocks
 * speed up {@link RoomType#MILL} and {@link RoomType#SMITHY} production cycles.
 */
public final class CreateCompat {
    private static final String CREATE_MOD_ID = "create";
    private static final int SCAN_RADIUS = 4;
    private static final float MAX_SPEED_BONUS = 1.0f;

    private CreateCompat() {
    }

    public static boolean isCreateLoaded() {
        return ModList.get().isLoaded(CREATE_MOD_ID);
    }

    /**
     * Returns a production speed multiplier ({@code 1.0f} base, up to {@code 2.0f} with Create RPM).
     * Safe to call from {@code production/} (#18) regardless of whether Create is installed.
     */
    public static float getProductionSpeedMultiplier(ServerLevel level, BlockPos stationPos, RoomType roomType) {
        if (!isCreateLoaded() || (roomType != RoomType.MILL && roomType != RoomType.SMITHY)) {
            return 1.0f;
        }
        float peakRpm = 0.0f;
        for (BlockPos pos : BlockPos.betweenClosed(
                stationPos.offset(-SCAN_RADIUS, -2, -SCAN_RADIUS),
                stationPos.offset(SCAN_RADIUS, 2, SCAN_RADIUS))) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) {
                continue;
            }
            String ns = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()).getNamespace();
            if (!CREATE_MOD_ID.equals(ns)) {
                continue;
            }
            float rpm = readKineticSpeed(be);
            if (rpm > peakRpm) {
                peakRpm = rpm;
            }
        }
        if (peakRpm <= 0.0f) {
            return 1.0f;
        }
        float bonus = Math.min(MAX_SPEED_BONUS, peakRpm / 128.0f);
        return 1.0f + bonus;
    }

    private static float readKineticSpeed(BlockEntity be) {
        try {
            Method getSpeed = be.getClass().getMethod("getSpeed");
            Object result = getSpeed.invoke(be);
            if (result instanceof Number num) {
                return Math.abs(num.floatValue());
            }
        } catch (ReflectiveOperationException ignored) {
            // Not a KineticBlockEntity
        }
        return 0.0f;
    }
}
