package o41i.uc.impl.routes;

import o41i.uc.api.route.IRoute;
import o41i.uc.api.route.IRouteContext;
import o41i.uc.api.transfer.ITransferWrapper;
import org.jetbrains.annotations.Nullable;

public class RandomRoute<T> implements IRoute<T> {
    @Override
    public @Nullable ITransferWrapper<T, ?> getNextEndpoint(IRouteContext<T> ctx) {
        var maxEndpoints = ctx.endpoints().size();
        if (maxEndpoints < 2) return ctx.endpoints().stream().findFirst().orElse(null);

        var rand = ctx.exportingConduit().getLevel().random;
        return ctx.endpoints().get(rand.nextInt(maxEndpoints));
    }
}
