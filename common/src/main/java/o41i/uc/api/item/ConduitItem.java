package o41i.uc.api.item;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import o41i.uc.api.Api;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.block.MultipartConduitBlock.Part;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.kind.IConduitKind;
import org.jetbrains.annotations.Nullable;

public final class ConduitItem extends BlockItem {
    public final IConduitKind<?> kind;

    public ConduitItem(IConduitKind<?> kind) {
        super(Api.CONDUIT.value(), new Item.Properties().stacksTo(64));
        this.kind = kind;
    }

    @Override public String getDescriptionId() { return getOrCreateDescriptionId(); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Part part = Part.byKind(kind);
        if (part == null) return InteractionResult.FAIL;
        var level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MultipartConduitBlock) || state.getValue(part.property)) {
            // Normal placement also works when clicking a face next to a cluster.
            pos = new BlockPlaceContext(context).getClickedPos();
            state = level.getBlockState(pos);
        }
        if (!(state.getBlock() instanceof MultipartConduitBlock) || state.getValue(part.property)) {
            return super.useOn(context);
        }
        var player = context.getPlayer();
        if (player != null && (!player.getAbilities().mayBuild || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand()))) {
            return InteractionResult.FAIL;
        }
        BlockState next = state.setValue(part.property, true);
        if (!level.isUnobstructed(next, pos, player == null ? CollisionContext.empty() : CollisionContext.of(player))) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof ConduitBlockEntity host) || !host.addPart(part)) {
            return InteractionResult.FAIL;
        }
        if (player == null || !player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        Part part = Part.byKind(kind);
        return state == null || part == null ? null : state.setValue(part.property, true);
    }
}
