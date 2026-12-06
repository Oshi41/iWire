package o41i.uc.api.route;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.capability.IUniStack;
import o41i.uc.api.transfer.ITransferResult;
import o41i.uc.api.transfer.ITransferWrapper;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public interface IRouteContext<T> {
    Level getLevel();
    ITransferWrapper<T, BlockEntity> exportingConduit();
    IUniStack<T> sending();
    List<ITransferWrapper<T, ?>> endpoints();
    @Nullable
    ITransferResult<T> lastSuccessfulTransfer();
}
