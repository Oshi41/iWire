package o41i.uc.api.item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import o41i.uc.api.Api;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.kind.IConduitKind;
import org.jetbrains.annotations.Nullable;

public final class ConduitItem extends BlockItem {
    public final IConduitKind<?> kind;

    public ConduitItem(IConduitKind<?> kind) {
        super(Api.CONDUIT.value(), new Item.Properties().stacksTo(64));
        this.kind = kind;
    }

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        if (state == null) return null;
        BooleanProperty property;
        if (kind == Api.ITEMS.value()) property = MultipartConduitBlock.ITEM;
        else if (kind == Api.FLUIDS.value()) property = MultipartConduitBlock.FLUID;
        else if (kind == Api.ENERGY.value()) property = MultipartConduitBlock.ENERGY;
        else return state;
        return state.setValue(property, true);
    }
}
