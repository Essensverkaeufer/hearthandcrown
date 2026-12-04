package com.hearthandcrown.core.block;

import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Town Hall Lectern block that anchors a settlement, lets co-op friends join,
 * and accepts emerald deposits into the village treasury.
 */
public class TownHallLecternBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final int MIN_VILLAGE_SPACING = 192;

    public TownHallLecternBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return ItemInteractionResult.SUCCESS;
        }
        if (stack.is(Items.EMERALD) && player.isShiftKeyDown()) {
            VillageSavedData savedData = VillageSavedData.get(serverLevel);
            Optional<VillageData> nearby = savedData.findNearest(pos, MIN_VILLAGE_SPACING);
            if (nearby.isPresent() && nearby.get().memberPlayerIds().contains(player.getUUID())) {
                int count = stack.getCount();
                savedData.depositEmeralds(nearby.get().villageId(), count);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(count);
                }
                player.displayClientMessage(
                        Component.translatable("message.hearthandcrown.lectern.deposited", count, nearby.get().name()),
                        false);
                return ItemInteractionResult.CONSUME;
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }

        VillageSavedData savedData = VillageSavedData.get(serverLevel);
        Optional<VillageData> nearby = savedData.findNearest(pos, MIN_VILLAGE_SPACING);
        if (nearby.isEmpty()) {
            String defaultName = player.getName().getString() + "'s Settlement";
            VillageData created = savedData.createVillage(defaultName, pos, player.getUUID());
            player.displayClientMessage(
                    Component.translatable("message.hearthandcrown.charter.founded", created.name()), false);
            return InteractionResult.CONSUME;
        }

        VillageData village = nearby.get();
        if (player.isShiftKeyDown() && !village.memberPlayerIds().contains(player.getUUID())) {
            savedData.addMember(village.villageId(), player.getUUID());
            player.displayClientMessage(
                    Component.translatable("message.hearthandcrown.charter.joined", village.name()), false);
        } else {
            int radius = savedData.getRadius(village.villageId());
            player.displayClientMessage(
                    Component.translatable("message.hearthandcrown.lectern.status",
                            village.name(), radius, village.memberPlayerIds().size(), village.treasuryEmeralds()),
                    false);
        }
        return InteractionResult.CONSUME;
    }
}
