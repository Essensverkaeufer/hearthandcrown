package com.hearthandcrown.core;

import com.google.gson.JsonObject;
import com.hearthandcrown.core.net.OnboardingToastPayload;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Optional;

/**
 * Sends a one-time onboarding toast (and Patchouli Chronicle if installed) on a player's first join.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public final class OnboardingHandler {
    public static final String ONBOARDED_KEY = "hearthandcrown_onboarded";

    private OnboardingHandler() {
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tryOnboard(player);
        }
    }

    /**
     * Marks the player as onboarded and delivers the first-join toast/book once.
     *
     * @return {@code true} if this was the player's first join; {@code false} if already onboarded.
     */
    public static boolean tryOnboard(ServerPlayer player) {
        CompoundTag persistent = player.getPersistentData();
        CompoundTag modPersisted = persistent.getCompound(Player.PERSISTED_NBT_TAG);
        if (modPersisted.getBoolean(ONBOARDED_KEY)) {
            return false;
        }
        modPersisted.putBoolean(ONBOARDED_KEY, true);
        persistent.put(Player.PERSISTED_NBT_TAG, modPersisted);

        if (ModList.get().isLoaded("patchouli")) {
            createChronicleBook(player.level()).ifPresent(book -> {
                if (!player.getInventory().add(book)) {
                    player.drop(book, false);
                }
            });
        }
        if (player.connection.hasChannel(OnboardingToastPayload.TYPE)) {
            player.connection.send(new OnboardingToastPayload());
        }
        return true;
    }

    private static Optional<ItemStack> createChronicleBook(Level level) {
        JsonObject root = new JsonObject();
        root.addProperty("id", "patchouli:guide_book");
        root.addProperty("count", 1);
        JsonObject components = new JsonObject();
        components.addProperty("patchouli:book", "hearthandcrown:chronicle");
        root.add("components", components);
        return ItemStack.CODEC.parse(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), root)
                .result();
    }
}
