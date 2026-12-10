package o41i.iW.api.item;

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
import o41i.iW.api.Api;
import o41i.iW.api.block.WireLayout;
import o41i.iW.api.blockentity.WireBlockEntity;
import o41i.iW.api.kind.IWireKind;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;

public final class WireItem extends BlockItem {
    public final IWireKind<?> kind;

    public WireItem(IWireKind<?> kind) {
        super(Api.WIRE.value(), new Item.Properties().stacksTo(64));
        this.kind = kind;
    }

    @Override public String getDescriptionId() { return getOrCreateDescriptionId(); }

    public @Nullable ResourceLocation type(ItemStack stack) {
        return Api.WIRE_TYPES_REGISTRY.getKey(kind);
    }

    public static ItemStack stackFor(ResourceLocation type) {
        for (Item registered : BuiltInRegistries.ITEM) {
            if (registered instanceof WireItem item && type.equals(item.type(ItemStack.EMPTY))) {
                return new ItemStack(item);
            }
        }
        throw new IllegalStateException("No wire item is registered for wire type " + type);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var type = type(context.getItemInHand());
        if (type == null || !Api.WIRE_TYPES_REGISTRY.containsKey(type)) return InteractionResult.FAIL;
        var level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof WireBlockEntity host) || host.contains(type)) {
            pos = new BlockPlaceContext(context).getClickedPos();
        }
        if (!(level.getBlockEntity(pos) instanceof WireBlockEntity host) || host.contains(type)) {
            return super.useOn(context);
        }
        var player = context.getPlayer();
        if (player != null && (!player.getAbilities().mayBuild || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand()))) {
            return InteractionResult.FAIL;
        }
        var next = new HashSet<>(host.types());
        next.add(type);
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!host.addPart(type)) return InteractionResult.FAIL;
        if (player == null || !player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        var type = type(context.getItemInHand());
        if (type == null || !Api.WIRE_TYPES_REGISTRY.containsKey(type)) return null;
        return super.getPlacementState(context);
    }
}
