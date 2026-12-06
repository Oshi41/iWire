package o41i.uc.impl.routes;

import o41i.uc.api.route.IRoute;
import o41i.uc.api.route.IRouteContext;
import o41i.uc.api.transfer.ITransferWrapper;
import org.jetbrains.annotations.Nullable;

public class RoundRobinRoute<T> implements IRoute<T> {
    @Override
    public @Nullable ITransferWrapper<T, ?> getNextEndpoint(IRouteContext<T> ctx) {
        var last = ctx.lastSuccessfulTransfer();

        if (last != null) {
            var node = last.to();
            var lastNode = ctx.endpoints()
                    .stream()
                    .filter(x -> x.equals(node))
                    .findFirst().orElse(null);
            if (lastNode != null) {
                var index = ctx.endpoints().indexOf(lastNode);
                if (index >= 0) {
                    index = Math.clamp(index + 1, 0, ctx.endpoints().size());
                    return ctx.endpoints().get(index);
                }
            }
        }

        return ctx.endpoints().stream().findFirst().orElse(null);
    }
}
