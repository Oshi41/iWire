package o41i.uc.api.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import o41i.uc.api.conduit.kind.IConduitKind;
import o41i.uc.api.registries.Blocks;
import o41i.uc.api.registries.ConduitKinds;

public final class ConduitItem extends BlockItem {
    public final IConduitKind<?> kind;

    public ConduitItem(IConduitKind<?> kind) {
        super(Blocks.CONDUIT.value(), new Item.Properties()
                .stacksTo(64)
        );
        this.kind = kind;
    }

    @Override
    public String getDescriptionId() {
        return "item.universal_conduits." + ConduitKinds.REGISTRY.getKey(kind).getPath() + "_conduit";
    }

    @Override
    public InteractionResult useOn(UseOnContext pContext) {
        return super.useOn(pContext);
    }
}