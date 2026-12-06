package o41i.uc.impl.routes;

import o41i.uc.api.route.IRoute;
import o41i.uc.api.route.IRouteContext;
import o41i.uc.api.transfer.ITransferWrapper;
import org.jetbrains.annotations.Nullable;

public class NearestRoute<T> implements IRoute<T> {
    @Override
    public @Nullable ITransferWrapper<T, ?> getNextEndpoint(IRouteContext<T> ctx) {
        return ctx.endpoints().getFirst();
    }
}
