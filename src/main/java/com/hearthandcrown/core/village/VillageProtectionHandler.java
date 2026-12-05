package com.hearthandcrown.core.village;

import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.HearthConfig;
import com.hearthandcrown.core.block.TownHallLecternBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Optional;

/**
 * Protects village territory from non-member block breaking, placing, and container access (#231).
 * Controlled by {@link HearthConfig#protectVillages()} and per-village visitor access toggle.
 * Raider/mob explosions are intentionally left unaffected.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public final class VillageProtectionHandler {

    private VillageProtectionHandler() {
    }

    private static boolean isCreativePlayer(Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            return sp.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.CREATIVE;
        }
        return player.isCreative();
    }

    public static boolean canModifyOrOpen(ServerLevel level, Player player, BlockPos pos) {
        if (!HearthConfig.protectVillages() || player == null || isCreativePlayer(player)) {
            return true;
        }
        VillageSavedData data = VillageSavedData.get(level);
        Optional<VillageData> villageOpt = data.findContaining(pos);
        if (villageOpt.isEmpty()) {
            return true;
        }
        VillageData village = villageOpt.get();
        if (data.isVisitorAccessAllowed(village.villageId())) {
            return true;
        }
        return village.memberPlayerIds().contains(player.getUUID());
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Player player = event.getPlayer();
        if (!canModifyOrOpen(level, player, event.getPos())) {
            event.setCanceled(true);
            player.displayClientMessage(Component.literal("This village is protected."), true);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!canModifyOrOpen(level, player, event.getPos())) {
            event.setCanceled(true);
            player.displayClientMessage(Component.literal("This village is protected."), true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        if (level.getBlockState(pos).getBlock() instanceof TownHallLecternBlock) {
            return; // Visitors may still interact with the Town Hall Lectern to request joining
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof Container) && !(be instanceof MenuProvider)) {
            return;
        }
        Player player = event.getEntity();
        if (!canModifyOrOpen(level, player, pos)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            player.displayClientMessage(Component.literal("This village is protected."), true);
        }
    }
}
