package o41i.uc.api.filter;

import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.conduit.IConduitType;
import o41i.uc.api.transfer.ITransferContext;
import o41i.uc.api.transfer.ITransferWrapper;

public interface IFilter<T> {
    boolean canApplyTo(IConduitType type);
    boolean shouldExport(ITransferWrapper<T, BlockEntity> from, ITransferContext<T> context);
    boolean shouldImport(ITransferWrapper<T, BlockEntity> to, ITransferContext<T> context);
}
