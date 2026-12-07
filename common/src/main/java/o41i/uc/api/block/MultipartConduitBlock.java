package o41i.uc.api.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uc.Constants;
import o41i.uc.api.Api;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.item.ConduitItem;
import o41i.uc.api.conduit.ConnectionMode;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class MultipartConduitBlock extends BaseEntityBlock {
    public static final MapCodec<MultipartConduitBlock> CODEC = simpleCodec(MultipartConduitBlock::new);
    private static final ResourceLocation PARTS = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "parts");

    public MultipartConduitBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ConduitBlockEntity(pos, state); }

    @Override @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != Api.CONDUIT_BLOCK_ENTITY.value()) return null;
        return (world, pos, current, entity) -> {
            if (entity instanceof ConduitBlockEntity host) ConduitBlockEntity.serverTick(world, pos, current, host);
        };
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && stack.getItem() instanceof ConduitItem item
                && level.getBlockEntity(pos) instanceof ConduitBlockEntity host) {
            host.addPart(item.type(stack));
        }
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof ConduitBlockEntity host && !host.types().isEmpty()) {
            return ConduitLayout.shape(level, pos, host.types());
        }
        // Empty / not-yet-synchronized hosts remain selectable.
        return Block.box(6, 6, 6, 10, 10, 10);
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof ConduitBlockEntity host) return ConduitLayout.shape(level, pos, host.types());
        return Shapes.empty();
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!(level.getBlockEntity(pos) instanceof ConduitBlockEntity host)) return InteractionResult.PASS;
        var selection = ConduitLayout.select(level, pos, host.types(), hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if (selection == null) return InteractionResult.PASS;
        var type = selection.type();
        // A collar can be clicked from any of its visible faces. Always configure
        // the adjacent machine's connection, not the normal of the clicked quad.
        var connectionSide = selection.connectionSide() == null ? hit.getDirection() : selection.connectionSide();
        if (!player.getAbilities().mayBuild || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (player.isShiftKeyDown()) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!host.removePart(type)) return InteractionResult.FAIL;
            if (!player.getAbilities().instabuild) popResource(level, pos, ConduitItem.stackFor(type));
            return InteractionResult.CONSUME;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (selection.connectionSide() == null) {
            if (!host.toggleConduitConnection(type, connectionSide)) return InteractionResult.PASS;
            boolean disconnected = host.getConduits().stream()
                    .filter(conduit -> conduit.conduitType().equals(type))
                    .anyMatch(conduit -> conduit.connectionDisconnected(connectionSide));
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.universal_conduits.conduit_connection",
                    net.minecraft.network.chat.Component.translatable(
                            "direction.universal_conduits." + connectionSide.getName()),
                    net.minecraft.network.chat.Component.translatable(
                            disconnected ? "connection_status.universal_conduits.disconnected"
                                    : "connection_status.universal_conduits.connected")
            ), true);
            return InteractionResult.CONSUME;
        }
        if (!host.cycleConnectionMode(type, connectionSide)) return InteractionResult.FAIL;
        ConnectionMode nextMode = host.getConduits().stream()
                .filter(conduit -> conduit.conduitType().equals(type))
                .map(conduit -> conduit.connectionMode(connectionSide))
                .findFirst().orElse(ConnectionMode.NONE);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                "message.universal_conduits.connection_mode",
                net.minecraft.network.chat.Component.translatable(
                        "direction.universal_conduits." + connectionSide.getName()),
                net.minecraft.network.chat.Component.translatable(
                        "connection_mode.universal_conduits."
                                + nextMode.name().toLowerCase(java.util.Locale.ROOT))
        ), true);
        return InteractionResult.CONSUME;
    }

    /** Invoked by loader break events before vanilla removes the entire block.
     * Return true to cancel whole-block mining, even when the ray no longer hits a part. */
    public static boolean interceptBreak(ServerLevel level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof ConduitBlockEntity host) || host.types().size() <= 1) return false;
        if (!player.getAbilities().mayBuild || !level.mayInteract(player, pos)) return true;
        var hit = player.pick(player.blockInteractionRange(), 1.0f, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK
                || !blockHit.getBlockPos().equals(pos)) return true;
        var type = ConduitLayout.at(level, pos, host.types(),
                blockHit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if (type == null) return true;
        var state = level.getBlockState(pos);
        boolean drops = player.hasCorrectToolForDrops(state);
        if (host.removePart(type) && !player.getAbilities().instabuild) {
            player.getMainHandItem().mineBlock(level, state, pos, player);
            if (drops) popResource(level, pos, ConduitItem.stackFor(type));
        }
        return true;
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ConduitBlockEntity host) {
            builder.withDynamicDrop(PARTS, output -> host.types().forEach(type -> output.accept(ConduitItem.stackFor(type))));
        }
        return super.getDrops(state, builder);
    }
}
