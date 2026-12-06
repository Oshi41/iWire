package o41i.uc.api.route;

import o41i.uc.api.transfer.ITransferWrapper;

import javax.annotation.Nullable;

public interface IRoute<T> {
    @Nullable
    ITransferWrapper<T, ?> getNextEndpoint(IRouteContext<T> ctx);
}
