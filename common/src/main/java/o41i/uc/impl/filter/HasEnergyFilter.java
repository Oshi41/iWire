package o41i.uc.impl.filter;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.API;
import o41i.uc.api.conduit.IConduitType;
import o41i.uc.api.filter.IFilter;
import o41i.uc.api.transfer.ITransferContext;
import o41i.uc.api.transfer.ITransferWrapper;

public class HasEnergyFilter implements IFilter {
    @Override
    public boolean canApplyTo(Holder.Reference<IConduitType> type) {
        return type == API.CONDUIT_TYPES.AE2
                || type == API.CONDUIT_TYPES.RS
                || type == API.CONDUIT_TYPES.ITEMS;
    }

    private boolean hasEnergy(Object stack) {
        if (!(stack instanceof ItemStack)) return false;

        // todo implement
        return false;
    }

    @Override
    public boolean shouldExport(ITransferWrapper<?, BlockEntity> from, ITransferContext<?> context) {
        return hasEnergy(context.amount().getSource());
    }

    @Override
    public boolean shouldImport(ITransferWrapper<?, BlockEntity> to, ITransferContext<?> context) {
        return hasEnergy(context.amount().getSource());
    }
}
