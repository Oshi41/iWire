package o41i.uc.api.transfer;

import o41i.uc.api.transfer.ITransferContext;

public interface ITransferResult<T> extends ITransferContext<T> {
    boolean isSuccess();
}
