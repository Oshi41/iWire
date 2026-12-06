package o41i.uc.api.filter;

import net.minecraft.core.Holder;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.conduit.IConduitType;
import o41i.uc.api.transfer.ITransferContext;
import o41i.uc.api.transfer.ITransferWrapper;

public interface IFilter {
    boolean canApplyTo(Holder.Reference<IConduitType> type);
    boolean shouldExport(ITransferWrapper<?, BlockEntity> from, ITransferContext<?> context);
    boolean shouldImport(ITransferWrapper<?, BlockEntity> to, ITransferContext<?> context);
}
