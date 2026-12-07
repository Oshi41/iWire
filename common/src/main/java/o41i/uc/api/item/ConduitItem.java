package o41i.uc.api.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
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
    // Null means the generic item carries a registry ID in CUSTOM_DATA.
    @Nullable public final IConduitKind<?> kind;
    private static final String TYPE = "conduit_type";

    public ConduitItem(@Nullable IConduitKind<?> kind) {
        super(Api.CONDUIT.value(), new Item.Properties().stacksTo(64));
        this.kind = kind;
    }

    @Override public String getDescriptionId() { return getOrCreateDescriptionId(); }

    public @Nullable ResourceLocation type(ItemStack stack) {
        if (kind != null) return Api.CONDUIT_TYPES_REGISTRY.getKey(kind);
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : ResourceLocation.tryParse(data.copyTag().getString(TYPE));
    }

    public static ItemStack stackFor(ResourceLocation type) {
        for (var holder : java.util.List.of(Api.ITEM_CONDUIT, Api.FLUID_CONDUIT, Api.ENERGY_CONDUIT)) {
            if (holder.value() instanceof ConduitItem item && type.equals(item.type(ItemStack.EMPTY))) {
                return new ItemStack(item);
            }
        }
        var stack = new ItemStack(Api.GENERIC_CONDUIT.value());
        var data = new CompoundTag();
        data.putString(TYPE, type.toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    @Override public Component getName(ItemStack stack) {
        if (kind != null) return super.getName(stack);
        var type = type(stack);
        return type == null ? super.getName(stack) : Component.translatableWithFallback(
                "conduit_kind." + type.getNamespace() + "." + type.getPath().replace('/', '.'),
                type.toString() + " Conduit");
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
