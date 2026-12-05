package com.hearthandcrown.client;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.UUID;

/**
 * Pure formatting and visibility rules for villager nameplates (#230).
 * Kept free of {@code net.minecraft.client} imports so GameTests can verify it on dedicated servers.
 */
public final class VillagerNameplateFormat {
    public static final double MAX_DISTANCE_BLOCKS = 8.0;
    public static final double MAX_DISTANCE_SQR = MAX_DISTANCE_BLOCKS * MAX_DISTANCE_BLOCKS;
    public static final int DEFAULT_MOOD = 75;

    private VillagerNameplateFormat() {
    }

    public static boolean shouldShowNameplate(double distanceSqr, boolean playerSneaking) {
        return !playerSneaking && distanceSqr <= MAX_DISTANCE_SQR;
    }

    public static ChatFormatting moodColor(int moodPercent) {
        if (moodPercent >= 70) {
            return ChatFormatting.GREEN;
        }
        if (moodPercent >= 40) {
            return ChatFormatting.GOLD;
        }
        return ChatFormatting.RED;
    }

    public static String professionIcon(ProfessionType profession) {
        if (profession == null) {
            return "\u2022";
        }
        return switch (profession) {
            case UNEMPLOYED -> "\u25CB";   // ○
            case BUILDER -> "\u2692";      // ⚒
            case HAULER -> "\u25A3";       // ▣
            case FARMER -> "\u2698";       // ⚘
            case LUMBERJACK -> "\u2663";   // ♣
            case MINER -> "\u26CF";        // ⛏
            case MILLER -> "\u2638";       // ☸
            case BAKER -> "\u2668";        // ♨
            case BLACKSMITH -> "\u2692";   // ⚒
            case CHEF -> "\u2615";         // ☕
            case BREWER -> "\u2615";       // ☕
            case APOTHECARY -> "\u271A";   // ✚
            case MERCHANT -> "\u2666";     // ♦
            case GUARD -> "\u26E8";        // ⛨
            case ARCHER -> "\u27B3";       // ➳
            case KNIGHT -> "\u2694";       // ⚔
            case NOBLE_STEWARD -> "\u2654";// ♔
        };
    }

    public static int resolveMood(UUID villagerId, List<VillageSnapshotPayload.VillagerSummary> roster) {
        if (villagerId == null || roster == null) {
            return DEFAULT_MOOD;
        }
        for (var entry : roster) {
            if (villagerId.equals(entry.villagerId())) {
                return entry.happiness();
            }
        }
        return DEFAULT_MOOD;
    }

    public static MutableComponent formatNameplate(String baseName, ProfessionType profession, int moodPercent) {
        String icon = professionIcon(profession);
        ChatFormatting color = moodColor(moodPercent);
        return Component.literal(icon + " ").withStyle(ChatFormatting.WHITE)
                .append(Component.literal(baseName == null ? "" : baseName).withStyle(color));
    }
}
