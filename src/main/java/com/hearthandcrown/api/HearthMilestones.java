package com.hearthandcrown.api;

import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;

/**
 * Contract helper allowing any module to award Hearth & Crown milestone advancements
 * without depending on {@code core/} trigger internals.
 */
public final class HearthMilestones {
    private static BiConsumer<ServerPlayer, String> sink = (player, id) -> {
    };

    private HearthMilestones() {
    }

    public static void registerSink(BiConsumer<ServerPlayer, String> milestoneSink) {
        sink = milestoneSink != null ? milestoneSink : (p, id) -> {
        };
    }

    public static void award(ServerPlayer player, String milestoneId) {
        if (player != null && milestoneId != null && !milestoneId.isEmpty()) {
            sink.accept(player, milestoneId);
        }
    }
}
