package o41i.uc.impl.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.impl.block.MultipartConduitBlockEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Server-only, dimension-local conduit network routing cache.
 *
 * Each cache entry describes the endpoints reachable from one conduit block
 * through other conduits carrying the SAME registered conduit type. It does
 * not retain BlockEntity/Container instances. All endpoints are resolved again
 * at transfer time, so inventories can disappear without becoming dangling
 * object references.
 *
 * Access only from the Minecraft server thread. No chunk loads are triggered.
 */
public final class ConduitNetworkCache {
    private static final int MAX_NODES_PER_SEARCH = 4096;
    private static final int MAX_CACHED_SOURCES = 256;

    private static final Map<ServerLevel, LevelCache> LEVELS = new WeakHashMap<>();

    private ConduitNetworkCache() {}

    /**
     * Direction is from the conduit holding the connection toward the inventory.
     * The inventory's exposed face is direction.getOpposite().
     */
    public record Endpoint(BlockPos conduitPos, BlockPos inventoryPos,
                           Direction direction, int distance, List<BlockPos> path) {}

    private record RouteKey(BlockPos origin, ResourceLocation type) {}

    private record SearchNode(BlockPos pos, int distance) {}

    private static final class LevelCache {
        final LinkedHashMap<RouteKey, List<Endpoint>> routes =
                new LinkedHashMap<>(16, 0.75f, true);

        void clear() {
            routes.clear();
        }

        void put(RouteKey key, List<Endpoint> endpoints) {
            routes.put(key, endpoints);
            while (routes.size() > MAX_CACHED_SOURCES) {
                routes.remove(routes.keySet().iterator().next());
            }
        }
    }

    public static void invalidate(ServerLevel level) {
        // Clear all per-origin entries in this dimension after ANY edit to a
        // conduit, adjacent inventory, or the topology of a connected network.
        LevelCache cache = LEVELS.get(level);
        if (cache != null) cache.clear();
    }

    public static List<Endpoint> endpoints(ServerLevel level, BlockPos origin,
                                           ResourceLocation type) {
        if (!level.hasChunkAt(origin)) return List.of();
        if (!(level.getBlockEntity(origin) instanceof MultipartConduitBlockEntity be)
                || !be.parts().contains(type)) return List.of();

        LevelCache cache = LEVELS.computeIfAbsent(level, key -> new LevelCache());
        RouteKey route = new RouteKey(origin.immutable(), type);
        List<Endpoint> result = cache.routes.get(route);
        if (result != null) return result;

        result = search(level, origin, type);
        cache.put(route, result);
        return result;
    }

    /** Breadth-first traversal gives shortest paths in number of conduit hops. */
    private static List<Endpoint> search(ServerLevel level, BlockPos origin,
                                         ResourceLocation type) {
        ArrayDeque<SearchNode> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        Map<BlockPos, Endpoint> inventories = new LinkedHashMap<>();
        Map<BlockPos, BlockPos> parents = new HashMap<>();

        BlockPos start = origin.immutable();
        visited.add(start);
        queue.addLast(new SearchNode(start, 0));

        while (!queue.isEmpty()) {
            SearchNode current = queue.removeFirst();
            if (!level.hasChunkAt(current.pos())) continue;
            BlockEntity entity = level.getBlockEntity(current.pos());
            if (!(entity instanceof MultipartConduitBlockEntity conduit)
                    || !conduit.parts().contains(type)) continue;

            for (Direction side : Direction.values()) {
                BlockPos neighborPos = current.pos().relative(side);
                if (!level.hasChunkAt(neighborPos)) continue;
                BlockEntity neighbor = level.getBlockEntity(neighborPos);

                if (neighbor instanceof MultipartConduitBlockEntity other) {
                    // A connection must exist on BOTH ends. Different types
                    // are never traversed, even inside the same block.
                    if (!conduit.parts().isConnected(type, side)
                            || !other.parts().contains(type)
                            || !other.parts().isConnected(type, side.getOpposite())) continue;

                    BlockPos next = neighborPos.immutable();
                    if (visited.add(next) && visited.size() <= MAX_NODES_PER_SEARCH) {
                        parents.put(next, current.pos());
                        queue.addLast(new SearchNode(next, current.distance() + 1));
                    }
                } else if (neighbor instanceof Container) {
                    // Expose an inventory adjacent to *any* node on this
                    // network. The first occurrence is on a shortest path.
                    BlockPos inventory = neighborPos.immutable();
                    inventories.putIfAbsent(inventory,
                            new Endpoint(current.pos(), inventory, side,
                                    current.distance() + 1, buildPath(parents, current.pos())));
                }
            }
        }

        return List.copyOf(new ArrayList<>(inventories.values()));
    }

    private static List<BlockPos> buildPath(Map<BlockPos, BlockPos> parents, BlockPos end) {
        List<BlockPos> nodes = new ArrayList<>();
        BlockPos at = end;
        while (at != null) {
            nodes.add(at);
            at = parents.get(at);
        }
        Collections.reverse(nodes);
        return List.copyOf(nodes);
    }
}
