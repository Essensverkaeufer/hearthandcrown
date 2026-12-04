package com.hearthandcrown.building;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * TekTopia-style Requirement Sign block placed inside a room to claim & validate it.
 */
public class RoomSignBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(2, 4, 2, 14, 14, 14);

    private final RoomType roomType;

    public RoomSignBlock(RoomType roomType, Properties properties) {
        super(properties);
        this.roomType = roomType;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public RoomType getRoomType() {
        return roomType;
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RoomSignBlockEntity(pos, state, roomType);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return type == com.hearthandcrown.core.HearthAndCrownMod.ROOM_SIGN_BE.get()
                ? (lvl, pos, st, be) -> {
                    if (be instanceof RoomSignBlockEntity signBe && lvl instanceof ServerLevel sl) {
                        signBe.serverTick(sl);
                    }
                }
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }

        Optional<VillageData> villageOpt = HearthServices.villages()
                .flatMap(vs -> vs.getNearestVillage(serverLevel, pos, 256));
        if (villageOpt.isEmpty()) {
            player.displayClientMessage(Component.literal("No founded village within 256 blocks. Use a Town Charter first!"), false);
            return InteractionResult.CONSUME;
        }

        if (level.getBlockEntity(pos) instanceof RoomSignBlockEntity signBe) {
            RoomScanner.ScanResult result = signBe.validateRoom(serverLevel, villageOpt.get().villageId());
            RoomScanner.spawnOutlineParticles(serverLevel, result.instance(), result.isValid());
            if (result.isValid()) {
                player.displayClientMessage(
                        Component.literal("[" + roomType.name() + "] Room Valid! (Tier " + result.instance().tierScore() + ")"),
                        false);
            } else {
                player.displayClientMessage(
                        Component.literal("[" + roomType.name() + "] Incomplete: " + String.join(", ", result.missingRequirements())),
                        false);
            }
        }
        return InteractionResult.CONSUME;
    }
}
