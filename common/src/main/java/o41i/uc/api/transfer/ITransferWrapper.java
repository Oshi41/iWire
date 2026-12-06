package o41i.uc.api.transfer;

import o41i.uc.api.location.ILocation;
import o41i.uc.api.capability.IUniStack;

import java.util.List;

public interface ITransferWrapper<T, TEntity> extends ILocation<TEntity> {
    List<IUniStack<T>> get();
    ITransferResult<T> insert(ITransferContext<T> ctx);
    ITransferResult<T> extract(ITransferContext<T> ctx);
}
