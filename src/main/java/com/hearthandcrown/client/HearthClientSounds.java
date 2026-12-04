package com.hearthandcrown.client;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Client-side UI and RTS sound feedback using vanilla sound events on the PLAYERS channel.
 */
public final class HearthClientSounds {

    private HearthClientSounds() {
    }

    public static void playPageTurn() {
        playLocal(SoundEvents.BOOK_PAGE_TURN, 0.7f, 1.0f);
    }

    public static void playRtsWhoosh(boolean entering) {
        playLocal(SoundEvents.PHANTOM_FLAP, 0.25f, entering ? 1.25f : 0.85f);
    }

    private static void playLocal(SoundEvent event, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            mc.level.playLocalSound(
                    mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    event, SoundSource.PLAYERS, volume, pitch, false);
        }
    }
}
