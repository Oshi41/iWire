package o41i.uc.api.conduit;

import o41i.uc.api.transfer.ITransferContext;

public interface IConduit<T> {
    long getTransferRate(ITransferContext<T> ctx);
    int getTicksDelay(ITransferContext<T> ctx);
}
