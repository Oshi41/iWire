package o41i.uc.api.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.Api;
import o41i.uc.api.block.ConduitLayout;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.kind.IConduitKind;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;

public final class ConduitItem extends BlockItem {
    public final IConduitKind<?> kind;

    public ConduitItem(IConduitKind<?> kind) {
        super(Api.CONDUIT.value(), new Item.Properties().stacksTo(64));
        this.kind = kind;
    }

    @Override public String getDescriptionId() { return getOrCreateDescriptionId(); }

    public @Nullable ResourceLocation type(ItemStack stack) {
        return Api.CONDUIT_TYPES_REGISTRY.getKey(kind);
    }

    public static ItemStack stackFor(ResourceLocation type) {
        for (Item registered : BuiltInRegistries.ITEM) {
            if (registered instanceof ConduitItem item && type.equals(item.type(ItemStack.EMPTY))) {
                return new ItemStack(item);
            }
        }
        throw new IllegalStateException("No conduit item is registered for conduit type " + type);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var type = type(context.getItemInHand());
        if (type == null || !Api.CONDUIT_TYPES_REGISTRY.containsKey(type)) return InteractionResult.FAIL;
        var level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof ConduitBlockEntity host) || host.contains(type)) {
            pos = new BlockPlaceContext(context).getClickedPos();
        }
        if (!(level.getBlockEntity(pos) instanceof ConduitBlockEntity host) || host.contains(type)) {
            return super.useOn(context);
        }
        var player = context.getPlayer();
        if (player != null && (!player.getAbilities().mayBuild || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand()))) {
            return InteractionResult.FAIL;
        }
        var next = new HashSet<>(host.types());
        next.add(type);
        for (var box : ConduitLayout.boxes(level, pos, next).get(type)) {
            if (!level.getEntities((net.minecraft.world.entity.Entity) null, box.move(pos),
                    entity -> !entity.isSpectator() && entity.blocksBuilding).isEmpty()) return InteractionResult.FAIL;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!host.addPart(type)) return InteractionResult.FAIL;
        if (player == null || !player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        var type = type(context.getItemInHand());
        if (type == null || !Api.CONDUIT_TYPES_REGISTRY.containsKey(type)) return null;
        for (var box : ConduitLayout.boxes(context.getLevel(), context.getClickedPos(), java.util.Set.of(type)).get(type)) {
            if (!context.getLevel().getEntities((net.minecraft.world.entity.Entity) null, box.move(context.getClickedPos()),
                    entity -> !entity.isSpectator() && entity.blocksBuilding).isEmpty()) return null;
        }
        return super.getPlacementState(context);
    }
}
