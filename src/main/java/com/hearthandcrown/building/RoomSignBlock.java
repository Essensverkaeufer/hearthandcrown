package com.hearthandcrown.building;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.HearthAndCrownMod;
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

        if (player.isShiftKeyDown()) {
            RoomType[] types = RoomType.values();
            RoomType nextType = types[(roomType.ordinal() + 1) % types.length];
            BlockState nextState = HearthAndCrownMod.ROOM_SIGNS.get(nextType).get().defaultBlockState()
                    .setValue(FACING, state.getValue(FACING));
            level.setBlock(pos, nextState, 3);
            player.displayClientMessage(
                    Component.translatable("message.hearthandcrown.sign.cycled", nextType.name()), true);
            return InteractionResult.CONSUME;
        }

        Optional<VillageData> villageOpt = HearthServices.villages()
                .flatMap(vs -> vs.getNearestVillage(serverLevel, pos, 256));
        if (villageOpt.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message.hearthandcrown.sign.no_village"), false);
            return InteractionResult.CONSUME;
        }

        if (level.getBlockEntity(pos) instanceof RoomSignBlockEntity signBe) {
            RoomScanner.ScanResult result = signBe.validateRoom(serverLevel, villageOpt.get().villageId());
            signBe.triggerOutline();
            RoomScanner.spawnOutlineParticles(serverLevel, result.instance(), result.isValid());
            if (result.isValid()) {
                player.displayClientMessage(
                        Component.translatable("message.hearthandcrown.sign.valid",
                                roomType.name(), result.instance().tierScore()),
                        false);
                RoomScanner.missingForNextTier(serverLevel, roomType, result.instance()).ifPresent(hint ->
                        player.displayClientMessage(
                                Component.literal(hint).withStyle(net.minecraft.ChatFormatting.YELLOW), false));
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    if (roomType == RoomType.HOUSE_TIER_1 || roomType == RoomType.HOUSE_TIER_2
                            || roomType == RoomType.HOUSE_TIER_3 || roomType == RoomType.MANOR) {
                        com.hearthandcrown.api.HearthMilestones.award(sp, "build_first_house");
                    } else if (roomType != RoomType.TOWN_HALL && roomType != RoomType.WAREHOUSE) {
                        com.hearthandcrown.api.HearthMilestones.award(sp, "build_first_workshop");
                    }
                }
            } else {
                player.displayClientMessage(
                        Component.translatable("message.hearthandcrown.sign.invalid_header", roomType.name()),
                        false);
                for (String req : result.missingRequirements()) {
                    player.displayClientMessage(
                            Component.translatable("message.hearthandcrown.sign.missing_item", req),
                            false);
                }
                RoomScanner.suggestRoomType(serverLevel, pos).ifPresent(suggestion -> {
                    if (suggestion.suggestedType() != roomType) {
                        String hint = suggestion.missingBlocks().isEmpty()
                                ? "all required blocks present (Shift+RMB sign to cycle)."
                                : "add " + String.join(", ", suggestion.missingBlocks()) + " to finish it.";
                        player.displayClientMessage(
                                Component.literal("This looks like a " + suggestion.suggestedType().name() + ": " + hint),
                                false);
                    }
                });
            }
        }
        return InteractionResult.CONSUME;
    }
}
