package com.hearthandcrown.core.item;

import com.hearthandcrown.api.HearthMilestones;
import com.hearthandcrown.api.event.VillageFoundedEvent;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.net.VillageNetwork;
import com.hearthandcrown.core.village.VillageNameGenerator;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Optional;

/**
 * Founders' Charter used to establish a new village or join a co-op settlement.
 */
public class TownCharterItem extends Item {
    private static final int MIN_VILLAGE_SPACING = 192;

    public TownCharterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        VillageSavedData savedData = VillageSavedData.get(serverLevel);
        Optional<VillageData> nearby = savedData.findNearest(player.blockPosition(), MIN_VILLAGE_SPACING);

        if (nearby.isPresent()) {
            VillageData village = nearby.get();
            if (!village.memberPlayerIds().contains(player.getUUID())) {
                boolean sent = savedData.requestJoin(
                        village.villageId(),
                        player.getUUID(),
                        player.getName().getString(),
                        serverLevel.getGameTime());
                if (sent) {
                    player.displayClientMessage(
                            Component.literal("Join request sent to " + village.name() + "."), false);
                    savedData.getOwnerId(village.villageId()).ifPresent(ownerId -> {
                        ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerId);
                        if (owner != null) {
                            owner.displayClientMessage(
                                    Component.literal(player.getName().getString()
                                            + " requested to join " + village.name()
                                            + ". Open the Town Hall Lectern to respond."),
                                    false);
                        }
                    });
                } else {
                    player.displayClientMessage(
                            Component.literal("Join request already pending for " + village.name() + "."), false);
                }
            } else {
                player.displayClientMessage(
                        Component.translatable("message.hearthandcrown.charter.status",
                                village.name(), village.memberPlayerIds().size(), village.treasuryEmeralds()), false);
            }
            return InteractionResultHolder.success(stack);
        }

        foundVillage(savedData, serverLevel, player.blockPosition(), player);
        return InteractionResultHolder.success(stack);
    }

    public static VillageData foundVillage(VillageSavedData savedData, ServerLevel serverLevel,
                                           BlockPos centerPos, Player founder) {
        String defaultName = VillageNameGenerator.generate(serverLevel.getRandom());
        VillageData created = savedData.createVillage(defaultName, centerPos, founder.getUUID());
        NeoForge.EVENT_BUS.post(new VillageFoundedEvent(created.villageId(), serverLevel, centerPos, founder));
        serverLevel.playSound(null, centerPos, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.9f, 1.0f);
        serverLevel.playSound(null, centerPos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.55f, 1.05f);
        founder.displayClientMessage(
                Component.translatable("message.hearthandcrown.charter.founded", created.name()), false);
        if (founder instanceof ServerPlayer serverPlayer) {
            VillageNetwork.sendSnapshot(serverPlayer);
            HearthMilestones.award(serverPlayer, "found_village");
        }
        return created;
    }
}
