package o41i.uc.api.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uc.Constants;
import o41i.uc.api.Api;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.conduit.ConnectionMode;
import o41i.uc.api.conduit.IConduit;

import java.util.*;

/** Shared geometry for rendering, collision and selection. Lanes are never packed
 * according to the installed parts or the number of connected machine ports. */
public final class ConduitLayout {
    private ConduitLayout() {}

    private static final double MARGIN = 2.0 / 16.0;
    private static final double PORT_DEPTH = MARGIN;
    private static final double BASE_DEPTH = 1.0 / 64.0;
    private static final double SPINE_DEPTH = 3.0 / 64.0;
    private static final double SOCKET_DEPTH = 5.0 / 64.0;
    private static final double SPINE_HALF = 1.0 / 32.0;
    private static final double HIT_EPSILON = 0.00001;

    // Reserve optional built-in types even when their integration is not loaded.
    // Third-party types follow in registry-ID order, identical in every host.
    private static final List<ResourceLocation> BUILT_INS = List.of(
            "ae2", "chemical", "energy", "essence", "fluids", "heat", "items", "mana", "rs")
            .stream().map(path -> ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path)).toList();

    enum Link { NONE, CONDUIT, MACHINE }

    record Connection(Link link, ConnectionMode mode) {
        static final Connection NONE = new Connection(Link.NONE, ConnectionMode.NONE);
        static final Connection CONDUIT = new Connection(Link.CONDUIT, ConnectionMode.NONE);
    }

    @FunctionalInterface
    interface Connections {
        Connection get(ResourceLocation type, Direction side);
    }

    public record Port(ResourceLocation type, Direction side, ConnectionMode mode,
                       AABB arm, AABB socket, AABB collar, List<AABB> supports) {
        public Port { supports = List.copyOf(supports); }
    }

    public record Connector(Direction side, List<AABB> housing, List<Port> ports) {
        public Connector {
            housing = List.copyOf(housing);
            ports = List.copyOf(ports);
        }
    }

    public record Geometry(Map<ResourceLocation, List<AABB>> pipes, List<Connector> connectors) {
        public Geometry {
            var copy = new LinkedHashMap<ResourceLocation, List<AABB>>();
            pipes.forEach((type, parts) -> copy.put(type, List.copyOf(parts)));
            pipes = Collections.unmodifiableMap(copy);
            connectors = List.copyOf(connectors);
        }
    }

    /** connectionSide is non-null when selecting a machine port or its pipe arm. */
    public record Selection(ResourceLocation type, Direction connectionSide) {}

    /** Each axis has a unique rank for each type. Any two perpendicular runs of
     * different types therefore differ on their shared transverse axis. */
    private record Lane(double x, double y, double z, double half) {
        AABB hub() { return new AABB(x-half, y-half, z-half, x+half, y+half, z+half); }
        double u(Direction side) { return side.getAxis() == Direction.Axis.X ? y : x; }
        double v(Direction side) { return side.getAxis() == Direction.Axis.Z ? y : z; }
    }

    // One entry per live host; weak keys ensure unloaded chunks and worlds are not retained.
    // Values contain only immutable IDs, modes and local geometry, never world/host references.
    private static final Map<ConduitBlockEntity, LayoutCache> CACHES = new WeakHashMap<>();

    private record PortKey(ResourceLocation type, Direction side) {}

    record Snapshot(Set<ResourceLocation> registered, Set<ResourceLocation> installed,
                    Map<PortKey, Connection> links) {
        Snapshot {
            registered = Set.copyOf(registered);
            installed = Set.copyOf(installed);
            links = Map.copyOf(links);
        }

        boolean sameTopology(Snapshot other) {
            if (!registered.equals(other.registered) || !installed.equals(other.installed)
                    || !links.keySet().equals(other.links.keySet())) return false;
            for (var entry : links.entrySet()) {
                if (entry.getValue().link() != other.links.get(entry.getKey()).link()) return false;
            }
            return true;
        }
    }

    static Snapshot snapshot(Collection<ResourceLocation> registered, Collection<ResourceLocation> installed,
                             Connections connections) {
        var links = new HashMap<PortKey, Connection>();
        for (var type : installed) {
            if (!registered.contains(type)) continue;
            for (Direction side : Direction.values()) {
                var connection = connections.get(type, side);
                if (connection.link() != Link.NONE) links.put(new PortKey(type, side), connection);
            }
        }
        return new Snapshot(Set.copyOf(registered), Set.copyOf(installed), links);
    }

    static final class LayoutCache {
        private Snapshot current;
        private Geometry geometry;
        private VoxelShape shape;

        private void refresh(Snapshot next) {
            if (next.equals(current)) return;
            if (current == null || !next.sameTopology(current)) shape = null;
            geometry = build(next.registered(), next.installed(), (type, side) ->
                    next.links().getOrDefault(new PortKey(type, side), Connection.NONE));
            current = next;
        }

        synchronized Geometry geometry(Snapshot next) {
            refresh(next);
            return geometry;
        }

        synchronized VoxelShape shape(Snapshot next) {
            refresh(next);
            if (shape == null) shape = ConduitLayout.shape(geometry);
            return shape;
        }
    }

    private record Query(LayoutCache cache, Snapshot snapshot) {}

    private static Query query(BlockGetter level, BlockPos pos, Collection<ResourceLocation> installed) {
        var registered = Api.CONDUIT_TYPES_REGISTRY == null
                ? Set.<ResourceLocation>of() : Api.CONDUIT_TYPES_REGISTRY.keySet();
        ConduitBlockEntity host = level != null && level.getBlockEntity(pos) instanceof ConduitBlockEntity entity
                ? entity : null;
        LayoutCache cache;
        if (host == null) cache = new LayoutCache();
        else synchronized (CACHES) {
            cache = CACHES.computeIfAbsent(host, ignored -> new LayoutCache());
        }
        if (level == null || installed.isEmpty() || Collections.disjoint(registered, installed)) {
            return new Query(cache, snapshot(registered, installed, (type, side) -> Connection.NONE));
        }
        var modes = new HashMap<ResourceLocation, IConduit>();
        if (host != null) {
            for (var conduit : host.getConduits()) modes.put(conduit.conduitType(), conduit);
        }
        var loaded = EnumSet.noneOf(Direction.class);
        var conduitNeighbors = new EnumMap<Direction, Set<ResourceLocation>>(Direction.class);
        for (Direction side : Direction.values()) {
            BlockPos neighbor = pos.relative(side);
            if (level instanceof Level world && !world.hasChunkAt(neighbor)) continue;
            loaded.add(side);
            if (level.getBlockEntity(neighbor) instanceof ConduitBlockEntity other) {
                conduitNeighbors.put(side, other.types());
            }
        }
        // Sample actual state, rather than relying on neighbor-update callbacks: this
        // also invalidates after chunk load/unload, packet updates, and mode changes.
        return new Query(cache, snapshot(registered, installed, (type, side) -> {
            var conduit = modes.get(type);
            return resolveConnection(loaded.contains(side), conduitNeighbors.get(side), type,
                    conduit != null && conduit.connectionAvailable(side),
                    conduit == null ? ConnectionMode.NONE : conduit.connectionMode(side));
        }));
    }

    public static Geometry geometry(BlockGetter level, BlockPos pos, Collection<ResourceLocation> installed) {
        var query = query(level, pos, installed);
        return query.cache().geometry(query.snapshot());
    }

    /** Null neighboringTypes means the loaded neighbor is not a conduit cluster.
     * Its machine capabilities are represented solely by synchronized availability. */
    static Connection resolveConnection(boolean loaded, Set<ResourceLocation> neighboringTypes,
                                        ResourceLocation type, boolean available, ConnectionMode mode) {
        if (!loaded) return Connection.NONE;
        if (neighboringTypes != null) {
            return neighboringTypes.contains(type) ? Connection.CONDUIT : Connection.NONE;
        }
        return available ? new Connection(Link.MACHINE, mode) : Connection.NONE;
    }

    static Geometry build(Collection<ResourceLocation> registered, Collection<ResourceLocation> installed,
                          Connections connections) {
        var ordered = new ArrayList<>(BUILT_INS);
        var extra = new TreeSet<>(registered);
        extra.removeAll(BUILT_INS);
        ordered.addAll(extra);
        var missing = new TreeSet<>(installed);
        missing.removeAll(ordered);
        double cell = (1 - 2 * MARGIN) / ordered.size();
        double half = Math.min(3.0 / 32.0, cell * 0.30);
        var lanes = lanes(ordered.size(), cell, half);
        double socketHalf = Math.min(cell * 0.46, half * 1.5);
        double collarHalf = Math.min(cell * 0.41, half * 1.3);
        var pipes = new LinkedHashMap<ResourceLocation, List<AABB>>();
        var ports = new EnumMap<Direction, List<Port>>(Direction.class);
        for (int i = 0; i < ordered.size(); i++) {
            var type = ordered.get(i);
            if (!installed.contains(type)) continue;
            Lane lane = lanes.get(i);
            AABB hub = lane.hub();
            var parts = new ArrayList<AABB>();
            parts.add(hub);
            for (Direction side : Direction.values()) {
                Connection connection = registered.contains(type) ? connections.get(type, side) : Connection.NONE;
                if (connection.link() == Link.NONE) continue;
                boolean machine = connection.link() == Link.MACHINE;
                AABB arm = arm(side, hub, machine ? PORT_DEPTH : 0);
                parts.add(arm);
                if (machine) {
                    double u = lane.u(side), v = lane.v(side);
                    AABB socket = faceBox(side, u - socketHalf, v - socketHalf, SPINE_DEPTH,
                            u + socketHalf, v + socketHalf, SOCKET_DEPTH);
                    AABB collar = faceBox(side, u - collarHalf, v - collarHalf, SOCKET_DEPTH,
                            u + collarHalf, v + collarHalf, PORT_DEPTH);
                    ports.computeIfAbsent(side, ignored -> new ArrayList<>()).add(
                            new Port(type, side, connection.mode(), arm, socket, collar,
                                    supports(side, u, v, Math.min(half, SPINE_HALF))));
                }
            }
            pipes.put(type, parts);
        }
        // Missing add-on IDs are still removable. They cannot move registered lanes.
        int index = 0;
        for (var type : missing) {
            double gap = MARGIN / missing.size();
            double c = (index++ + 0.5) * gap, w = gap * 0.30;
            pipes.put(type, List.of(new AABB(c-w, c-w, c-w, c+w, c+w, c+w)));
        }
        var connectors = new ArrayList<Connector>();
        for (Direction side : Direction.values()) {
            if (ports.containsKey(side)) connectors.add(new Connector(side, housing(side, lanes, socketHalf), ports.get(side)));
        }
        return new Geometry(pipes, connectors);
    }

    private static List<Lane> lanes(int count, double cell, double half) {
        // Independent, bijective axis permutations spread endpoints over a face
        // instead of putting every pipe on a single diagonal. The registry order
        // is the only input: adding/removing installed tubes never reorders them.
        int yStride = coprimeStride(count, count - 2, -1);
        int zStride = coprimeStride(count, count - 4, yStride);
        var lanes = new ArrayList<Lane>(count);
        for (int i = 0; i < count; i++) {
            int y = (int)(((long)i * yStride + count - 1) % count);
            int z = (int)(((long)i * zStride + count - 1) % count);
            lanes.add(new Lane(MARGIN + (i + 0.5) * cell,
                    MARGIN + (y + 0.5) * cell, MARGIN + (z + 0.5) * cell, half));
        }
        return lanes;
    }

    private static int coprimeStride(int count, int start, int excluded) {
        for (int stride = start; stride > 0; stride--) {
            if (stride != excluded && gcd(stride, count) == 1) return stride;
        }
        // With at least nine reserved built-ins there is always a valid stride.
        throw new IllegalStateException("No unique conduit lane stride");
    }

    private static int gcd(int a, int b) {
        while (b != 0) { int r = a % b; a = b; b = r; }
        return a;
    }

    private static List<AABB> housing(Direction side, List<Lane> lanes, double socketHalf) {
        // Two stepped central mounting plates and a fixed spine. No part of the
        // common housing changes size or position as machine ports come and go.
        var result = new ArrayList<AABB>();
        result.add(faceBox(side, 0.375, 0.375, 0, 0.625, 0.625, BASE_DEPTH / 2));
        result.add(faceBox(side, 0.40625, 0.40625, BASE_DEPTH / 2, 0.59375, 0.59375, BASE_DEPTH));
        result.add(faceBox(side, MARGIN, 0.5 - SPINE_HALF, BASE_DEPTH,
                1 - MARGIN, 0.5 + SPINE_HALF, SPINE_DEPTH));
        // The small raised center cap must clear every reserved socket, including
        // absent types, so it never pops in/out when a new cable is connected.
        double capHalf = 1.0 / 16.0;
        for (Lane lane : lanes) {
            double distance = Math.max(Math.abs(lane.u(side) - 0.5), Math.abs(lane.v(side) - 0.5));
            capHalf = Math.min(capHalf, distance - socketHalf - 1.0 / 256.0);
        }
        if (capHalf >= 1.0 / 64.0) {
            result.add(faceBox(side, 0.5-capHalf, 0.5-capHalf, SPINE_DEPTH,
                    0.5+capHalf, 0.5+capHalf, SOCKET_DEPTH));
        }
        return result;
    }

    private static List<AABB> supports(Direction side, double u, double v, double half) {
        var result = new ArrayList<AABB>();
        double lower = 0.5 - SPINE_HALF, upper = 0.5 + SPINE_HALF;
        // Individual teeth project from the spine towards fixed spatial lanes.
        // Stop at its surface rather than placing coincident geometry on top of it.
        if (v - half < lower) result.add(faceBox(side, u-half, v-half, BASE_DEPTH,
                u+half, lower, SPINE_DEPTH));
        if (v + half > upper) result.add(faceBox(side, u-half, upper, BASE_DEPTH,
                u+half, v+half, SPINE_DEPTH));
        return result;
    }

    private static AABB arm(Direction side, AABB hub, double depth) {
        return switch (side) {
            case WEST -> new AABB(depth, hub.minY, hub.minZ, hub.minX, hub.maxY, hub.maxZ);
            case EAST -> new AABB(hub.maxX, hub.minY, hub.minZ, 1-depth, hub.maxY, hub.maxZ);
            case DOWN -> new AABB(hub.minX, depth, hub.minZ, hub.maxX, hub.minY, hub.maxZ);
            case UP -> new AABB(hub.minX, hub.maxY, hub.minZ, hub.maxX, 1-depth, hub.maxZ);
            case NORTH -> new AABB(hub.minX, hub.minY, depth, hub.maxX, hub.maxY, hub.minZ);
            case SOUTH -> new AABB(hub.minX, hub.minY, hub.maxZ, hub.maxX, hub.maxY, 1-depth);
        };
    }

    /** Face-local U,V are the remaining world axes in XYZ order; depth is inward. */
    static AABB faceBox(Direction side, double u, double v, double d,
                        double U, double V, double D) {
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double lo = positive ? 1-D : d, hi = positive ? 1-d : D;
        return switch (side.getAxis()) {
            case X -> new AABB(lo, u, v, hi, U, V);
            case Y -> new AABB(u, lo, v, U, hi, V);
            case Z -> new AABB(u, v, lo, U, V, hi);
        };
    }

    /** Arrow texture points towards decreasing V. IMPORT means machine -> conduit. */
    public static boolean reverseArrowV(Direction side, ConnectionMode mode) {
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        return mode != ConnectionMode.NONE && (positive == (mode == ConnectionMode.EXPORT));
    }

    public static Map<ResourceLocation, List<AABB>> boxes(BlockGetter level, BlockPos pos,
                                                          Collection<ResourceLocation> installed) {
        return geometry(level, pos, installed).pipes();
    }

    public static VoxelShape shape(BlockGetter level, BlockPos pos, Collection<ResourceLocation> installed) {
        var query = query(level, pos, installed);
        return query.cache().shape(query.snapshot());
    }

    static VoxelShape shape(Geometry geometry) {
        var solids = new ArrayList<VoxelShape>();
        for (var parts : geometry.pipes().values())
            for (AABB box : parts) solids.add(Shapes.create(box));
        for (Connector connector : geometry.connectors()) {
            for (AABB box : connector.housing()) solids.add(Shapes.create(box));
            for (Port port : connector.ports()) {
                solids.add(Shapes.create(port.socket()));
                solids.add(Shapes.create(port.collar()));
                for (AABB box : port.supports()) solids.add(Shapes.create(box));
            }
        }
        // Shapes.or optimizes the entire accumulated voxel grid on every call.
        // Merge in a balanced tree without repeatedly optimizing intermediate grids.
        // The exact union is retained; no full-block approximation or lost hitboxes.
        return union(solids, 0, solids.size());
    }

    private static VoxelShape union(List<VoxelShape> shapes, int from, int to) {
        if (from == to) return Shapes.empty();
        if (to - from == 1) return shapes.get(from);
        int mid = (from + to) >>> 1;
        return Shapes.joinUnoptimized(union(shapes, from, mid), union(shapes, mid, to), BooleanOp.OR);
    }

    public static Selection select(BlockGetter level, BlockPos pos, Collection<ResourceLocation> installed, Vec3 local) {
        return select(geometry(level, pos, installed), local);
    }

    static Selection select(Geometry geometry, Vec3 local) {
        // A ray hitting any lateral face of a machine port configures the actual
        // machine-facing side, not the normal of the tiny collar's hit surface.
        for (Connector connector : geometry.connectors()) {
            for (Port port : connector.ports()) {
                if (hit(port.collar(), local) || hit(port.socket(), local) || hit(port.arm(), local))
                    return new Selection(port.type(), port.side());
            }
        }
        for (var entry : geometry.pipes().entrySet())
            for (AABB box : entry.getValue())
                if (hit(box, local)) return new Selection(entry.getKey(), null);
        for (Connector connector : geometry.connectors())
            for (Port port : connector.ports())
                for (AABB support : port.supports())
                    if (hit(support, local)) return new Selection(port.type(), port.side());
        // Shared mounting plates and spine deliberately do not select a random pipe.
        return null;
    }

    private static boolean hit(AABB box, Vec3 point) { return box.inflate(HIT_EPSILON).contains(point); }

    public static ResourceLocation at(BlockGetter level, BlockPos pos, Collection<ResourceLocation> installed, Vec3 local) {
        Selection selection = select(level, pos, installed, local);
        return selection == null ? null : selection.type();
    }
}
