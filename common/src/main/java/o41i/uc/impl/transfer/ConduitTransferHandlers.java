package o41i.uc.impl.transfer;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import o41i.uc.Constants;
import o41i.uc.impl.block.MultipartConduitBlockEntity;
import o41i.uc.impl.network.ConduitNetworkCache;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Resource-type dispatch for server-side transport. Mods can register a handler
 * for any registered ConduitType without changing the multipart/network code.
 * Handlers are expected to execute only on the server thread.
 *
 * Built in: vanilla Container item transport. Fluids, energy, etc. need
 * loader-specific resource adapters and are intentionally not faked here.
 */
public final class ConduitTransferHandlers {
    public static final ResourceLocation ITEMS =
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "items");

    @FunctionalInterface
    public interface Handler {
        void transfer(ServerLevel level, MultipartConduitBlockEntity source,
                      ResourceLocation type, List<ConduitNetworkCache.Endpoint> endpoints);
    }

    private static final Map<ResourceLocation, Handler> HANDLERS = new HashMap<>();

    static {
        HANDLERS.put(ITEMS, ItemConduitTransfer::transfer);
    }

    private ConduitTransferHandlers() {}

    public static void register(ResourceLocation type, Handler handler) {
        HANDLERS.put(Objects.requireNonNull(type), Objects.requireNonNull(handler));
    }

    public static void tick(ServerLevel level, MultipartConduitBlockEntity source,
                            ResourceLocation type) {
        Handler handler = HANDLERS.get(type);
        if (handler == null) return;

        List<ConduitNetworkCache.Endpoint> reachable =
                ConduitNetworkCache.endpoints(level, source.getBlockPos(), type);
        if (!reachable.isEmpty()) handler.transfer(level, source, type, reachable);
    }
}
