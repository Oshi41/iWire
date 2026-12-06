package o41i.uc.api.transfer;

import o41i.uc.api.stack.IUniStack;

public interface ITransferContext<T> {
    ITransferWrapper<T, ?> from();
    ITransferWrapper<T, ?> to();
    IUniStack<T> amount();
    boolean simulate();
}
