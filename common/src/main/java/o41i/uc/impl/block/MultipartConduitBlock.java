package o41i.uc.impl.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uc.api.API;
import o41i.uc.impl.network.ConduitNetworkCache;
import o41i.uc.impl.transfer.ConduitTransferHandlers;

import java.util.List;

/** A single world block that contains one part of every registered conduit type. */
public class MultipartConduitBlock extends BaseEntityBlock {
    public static final MapCodec<MultipartConduitBlock> CODEC = simpleCodec(MultipartConduitBlock::new);
    private static final VoxelShape CORE = box(5, 5, 5, 11, 11, 11);

    public MultipartConduitBlock(Properties properties) { super(properties.noOcclusion()); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultipartConduitBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != API.BLOCK_ENTITIES.CONDUIT.value()) return null;
        return (tickLevel, pos, tickState, entity) -> {
            if (tickLevel instanceof ServerLevel serverLevel
                    && entity instanceof MultipartConduitBlockEntity conduit) {
                conduit.serverTick(serverLevel);
            }
        };
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape shape = CORE;
        if (level.getBlockEntity(pos) instanceof MultipartConduitBlockEntity be) {
            for (ResourceLocation id : be.parts().types()) {
                for (Direction side : Direction.values()) {
                    if (!be.parts().isConnected(id, side)) continue;
                    VoxelShape arm = switch (side) {
                        case DOWN -> box(5, 0, 5, 11, 5, 11);
                        case UP -> box(5, 11, 5, 11, 16, 11);
                        case NORTH -> box(5, 5, 0, 11, 11, 5);
                        case SOUTH -> box(5, 5, 11, 11, 11, 16);
                        case WEST -> box(0, 5, 5, 5, 11, 11);
                        case EAST -> box(11, 5, 5, 16, 11, 11);
                    };
                    shape = Shapes.or(shape, arm);
                }
            }
        }
        return shape;
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos,
                                             net.minecraft.world.level.block.Block sourceBlock,
                                             BlockPos sourcePos, boolean isMoving) {
        super.neighborChanged(state, level, pos, sourceBlock, sourcePos, isMoving);
        if (level instanceof ServerLevel serverLevel) {
            // Inventories next to a conduit can change without altering
            // connections, so invalidate the cached endpoint list as well.
            ConduitNetworkCache.invalidate(serverLevel);
        }
        if (level.getBlockEntity(pos) instanceof MultipartConduitBlockEntity be) be.refreshConnections();
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                           Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MultipartConduitBlockEntity be)) return InteractionResult.PASS;
        if (player.isShiftKeyDown() && !be.parts().isEmpty()) {
            if (!level.isClientSide) {
                List<ResourceLocation> ids = be.parts().orderedTypes();
                be.remove(ids.get(ids.size() - 1));
                if (be.parts().isEmpty()) level.removeBlock(pos, false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // With an empty hand, cycle the item layer's IO mode on the clicked
        // face: INSERT -> EXTRACT -> EXTRACT_INSERT -> NONE -> INSERT.
        if (be.parts().contains(ConduitTransferHandlers.ITEMS)) {
            if (!level.isClientSide) {
                var next = be.cycleMode(ConduitTransferHandlers.ITEMS, hit.getDirection());
                player.displayClientMessage(Component.literal(
                        "Items / " + hit.getDirection().getName() + ": " + next.name()), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }
}
