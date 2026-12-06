package o41i.uc.api.route;

import o41i.uc.api.transfer.ITransferResult;
import o41i.uc.api.transfer.ITransferWrapper;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;
import java.util.List;

public interface IRouteContext<T> {
    ITransferWrapper<T, BlockEntity> exportingConduit();
    List<ITransferWrapper<T, ?>> endpoints();
    @Nullable
    ITransferResult<T> lastSuccessfulTransfer();
}
