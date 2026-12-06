package o41i.uc.api.transfer;

public interface ITransferResult<T> extends ITransferContext<T> {
    boolean isSuccess();
}
