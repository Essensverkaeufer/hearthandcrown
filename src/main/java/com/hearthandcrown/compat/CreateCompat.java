package com.hearthandcrown.compat;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthConfig;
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

    private CreateCompat() {
    }

    public static boolean isCreateLoaded() {
        return ModList.get().isLoaded(CREATE_MOD_ID);
    }

    public static int getBonusPercent(ServerLevel level, BlockPos stationPos, RoomType roomType) {
        return Math.round((getProductionSpeedMultiplier(level, stationPos, roomType) - 1.0f) * 100.0f);
    }

    /**
     * Returns a production speed multiplier ({@code 1.0f} base, up to {@code 1 + createMaxSpeedBonus}).
     * Safe to call from {@code production/} (#18) regardless of whether Create is installed.
     */
    public static float getProductionSpeedMultiplier(ServerLevel level, BlockPos stationPos, RoomType roomType) {
        if (!isCreateLoaded() || (roomType != RoomType.MILL && roomType != RoomType.SMITHY)) {
            return 1.0f;
        }
        int scanRadius = HearthConfig.createScanRadius();
        float maxBonus = HearthConfig.createMaxSpeedBonus();
        if (maxBonus <= 0.0f) {
            return 1.0f;
        }
        float peakRpm = 0.0f;
        for (BlockPos pos : BlockPos.betweenClosed(
                stationPos.offset(-scanRadius, -2, -scanRadius),
                stationPos.offset(scanRadius, 2, scanRadius))) {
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
        float bonus = Math.min(maxBonus, (peakRpm / 128.0f) * maxBonus);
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
