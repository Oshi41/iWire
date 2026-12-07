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

/** Shared geometry for rendering, collision and selection. The installed bundle
 * determines thickness and packing. Opposite conduit faces use the same common
 * type set, so independently computed neighboring meshes always meet. */
public final class ConduitLayout {
    private ConduitLayout() {}

    private static final double MARGIN = 2.0 / 16.0;
    private static final double PORT_DEPTH = MARGIN;
    private static final double BASE_DEPTH = 1.0 / 64.0;
    private static final double SPINE_DEPTH = 3.0 / 64.0;
    private static final double SOCKET_DEPTH = 5.0 / 64.0;
    private static final double SPINE_HALF = 1.0 / 32.0;
    private static final double HIT_EPSILON = 0.00001;
    private static final double ADAPTER_STUB = MARGIN / 8;
    private static final int ADAPTER_SLICES = 4;
    private static final double GEOMETRY_EPSILON = 1e-10;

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

    /** A short straight stub at each end of a tapered/offset rectangular pipe.
     * The middle is rendered as four quads; conservative swept boxes are used
     * for the cached Minecraft voxel shape and ray selection. */
    public record Adapter(ResourceLocation type, Direction side, AABB inner, AABB outer,
                          List<AABB> hitboxes) {
        public Adapter { hitboxes = List.copyOf(hitboxes); }
    }

    public record Geometry(Map<ResourceLocation, List<AABB>> pipes, List<Connector> connectors,
                           List<Adapter> adapters) {
        public Geometry {
            var copy = new LinkedHashMap<ResourceLocation, List<AABB>>();
            pipes.forEach((type, parts) -> copy.put(type, List.copyOf(parts)));
            pipes = Collections.unmodifiableMap(copy);
            connectors = List.copyOf(connectors);
            adapters = List.copyOf(adapters);
        }
        public Geometry(Map<ResourceLocation, List<AABB>> pipes, List<Connector> connectors) {
            this(pipes, connectors, List.of());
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
            if (conduit != null && conduit.connectionDisconnected(side)) return Connection.NONE;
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

    /** Target side length in Minecraft texture pixels (one block = 16 px). */
    static double targetDiameter(int count) {
        if (count < 1) throw new IllegalArgumentException("Empty bundle has no diameter");
        return (count <= 3 ? 3.0 : count <= 7 ? 1.5 : 1.125) / 16.0;
    }

    // Keep a deterministic order on every axis. Compact ranks are restrictions
    // of these orders, never a new permutation depending on the active subset.
    private record LaneOrder(List<ResourceLocation> x, List<ResourceLocation> y, List<ResourceLocation> z) {}
    private record Profile(Map<ResourceLocation, Lane> lanes, double half,
                           double socketHalf, double collarHalf) {}

    private static LaneOrder laneOrder(List<ResourceLocation> ordered) {
        int count = ordered.size();
        int yStride = coprimeStride(count, count - 2, -1);
        int zStride = coprimeStride(count, count - 4, yStride);
        var y = new ResourceLocation[count];
        var z = new ResourceLocation[count];
        for (int i = 0; i < count; i++) {
            y[(int)(((long)i * yStride + count - 1) % count)] = ordered.get(i);
            z[(int)(((long)i * zStride + count - 1) % count)] = ordered.get(i);
        }
        return new LaneOrder(ordered, List.of(y), List.of(z));
    }

    private static Map<ResourceLocation, Double> axisPositions(List<ResourceLocation> order,
                                                               Set<ResourceLocation> active, double cell) {
        var result = new HashMap<ResourceLocation, Double>();
        int rank = 0;
        for (var type : order) {
            if (active.contains(type)) result.put(type, MARGIN + (rank++ + 0.5) * cell);
        }
        return result;
    }

    private static Profile profile(LaneOrder order, Set<ResourceLocation> active) {
        if (active.isEmpty()) return new Profile(Map.of(), 0, 0, 0);
        double cell = (1 - 2 * MARGIN) / active.size();
        // Large add-on registries can require thinner lanes. Reserve a gap on
        // each axis and leave room for the visible collar and socket.
        double half = Math.min(targetDiameter(active.size()) / 2, cell * 0.44);
        var x = axisPositions(order.x(), active, cell);
        var y = axisPositions(order.y(), active, cell);
        var z = axisPositions(order.z(), active, cell);
        var lanes = new HashMap<ResourceLocation, Lane>();
        for (var type : active) lanes.put(type, new Lane(x.get(type), y.get(type), z.get(type), half));
        return new Profile(lanes, half, Math.min(cell * 0.48, half * 1.20),
                Math.min(cell * 0.46, half * 1.10));
    }

    static Geometry build(Collection<ResourceLocation> registered, Collection<ResourceLocation> installed,
                          Connections connections) {
        var ordered = new ArrayList<>(BUILT_INS);
        var extra = new TreeSet<>(registered);
        extra.removeAll(BUILT_INS);
        ordered.addAll(extra);
        var missing = new TreeSet<>(installed);
        missing.removeAll(ordered);
        var active = new LinkedHashSet<ResourceLocation>();
        for (var id : ordered) if (installed.contains(id)) active.add(id);
        var order = laneOrder(ordered);
        var local = profile(order, active);
        var registeredTypes = Set.copyOf(registered);
        var links = new HashMap<PortKey, Connection>();
        var faceTypes = new EnumMap<Direction, Set<ResourceLocation>>(Direction.class);
        var machineFaces = EnumSet.noneOf(Direction.class);
        for (var type : active) {
            if (!registeredTypes.contains(type)) continue;
            for (var side : Direction.values()) {
                var connection = connections.get(type, side);
                if (connection.link() == Link.NONE) continue;
                links.put(new PortKey(type, side), connection);
                if (connection.link() == Link.CONDUIT) {
                    faceTypes.computeIfAbsent(side, ignored -> new LinkedHashSet<>()).add(type);
                } else machineFaces.add(side);
            }
        }
        var faceProfiles = new EnumMap<Direction, Profile>(Direction.class);
        // A real face is either a neighboring conduit cluster or a machine.
        // The defensive mixed-face fallback keeps local lanes if an API caller
        // supplies both link kinds on one face, avoiding crossing machine ports.
        faceTypes.forEach((side, types) -> faceProfiles.put(side,
                types.equals(active) || machineFaces.contains(side) ? local : profile(order, types)));
        var pipes = new LinkedHashMap<ResourceLocation, List<AABB>>();
        var ports = new EnumMap<Direction, List<Port>>(Direction.class);
        var adapterTypes = new EnumMap<Direction, List<ResourceLocation>>(Direction.class);
        for (var type : active) {
            Lane lane = local.lanes().get(type);
            AABB hub = lane.hub();
            var parts = new ArrayList<AABB>();
            parts.add(hub);
            for (Direction side : Direction.values()) {
                Connection connection = links.getOrDefault(new PortKey(type, side), Connection.NONE);
                if (connection.link() == Link.NONE) continue;
                boolean machine = connection.link() == Link.MACHINE;
                Lane end = machine ? lane : faceProfiles.get(side).lanes().get(type);
                boolean adapting = !machine && !sameSection(lane, end, side);
                AABB arm = arm(side, hub, machine || adapting ? PORT_DEPTH : 0);
                parts.add(arm);
                if (adapting) adapterTypes.computeIfAbsent(side, ignored -> new ArrayList<>()).add(type);
                if (machine) {
                    double u = lane.u(side), v = lane.v(side);
                    double socketHalf = local.socketHalf(), collarHalf = local.collarHalf();
                    AABB socket = faceBox(side, u - socketHalf, v - socketHalf, SPINE_DEPTH,
                            u + socketHalf, v + socketHalf, SOCKET_DEPTH);
                    AABB collar = faceBox(side, u - collarHalf, v - collarHalf, SOCKET_DEPTH,
                            u + collarHalf, v + collarHalf, PORT_DEPTH);
                    ports.computeIfAbsent(side, ignored -> new ArrayList<>()).add(
                            new Port(type, side, connection.mode(), arm, socket, collar,
                                    supports(side, u, v, Math.min(local.half(), SPINE_HALF))));
                }
            }
            pipes.put(type, parts);
        }
        // Unknown/removed add-ons remain selectable in a corner. Their data
        // cannot resize or move any usable lanes.
        int index = 0;
        for (var type : missing) {
            double gap = MARGIN / missing.size();
            double c = (index++ + 0.5) * gap, w = gap * 0.30;
            pipes.put(type, List.of(new AABB(c-w, c-w, c-w, c+w, c+w, c+w)));
        }
        var connectors = new ArrayList<Connector>();
        var adapters = new ArrayList<Adapter>();
        for (Direction side : Direction.values()) {
            if (ports.containsKey(side)) connectors.add(new Connector(side, housing(side), ports.get(side)));
            if (adapterTypes.containsKey(side)) adapters.addAll(adapters(side, local, faceProfiles.get(side),
                    faceTypes.get(side), adapterTypes.get(side)));
        }
        return new Geometry(pipes, connectors, adapters);
    }

    private static boolean sameSection(Lane a, Lane b, Direction side) {
        return a.u(side) == b.u(side) && a.v(side) == b.v(side) && a.half() == b.half();
    }

    private static AABB section(Direction side, Lane lane, double depth, double endDepth) {
        return faceBox(side, lane.u(side)-lane.half(), lane.v(side)-lane.half(), depth,
                lane.u(side)+lane.half(), lane.v(side)+lane.half(), endDepth);
    }

    private static double mix(double a, double b, double t) {
        return a + (b-a)*t;
    }

    // Each face shares the same axial slice boundaries. The union of the two
    // endpoint rectangles encloses a linearly swept rectangular pipe exactly
    // in the axial direction and conservatively in the two transverse axes.
    private static AABB sweptBox(Direction side, Lane local, Lane face, double t0, double t1) {
        double aU = local.u(side), bU = face.u(side), aV = local.v(side), bV = face.v(side);
        double h0 = mix(local.half(), face.half(), t0), h1 = mix(local.half(), face.half(), t1);
        double u0 = mix(aU,bU,t0), u1 = mix(aU,bU,t1), v0 = mix(aV,bV,t0), v1 = mix(aV,bV,t1);
        double d0 = mix(MARGIN-ADAPTER_STUB, ADAPTER_STUB, t1);
        double d1 = mix(MARGIN-ADAPTER_STUB, ADAPTER_STUB, t0);
        return faceBox(side, Math.min(u0-h0,u1-h1), Math.min(v0-h0,v1-h1), d0,
                Math.max(u0+h0,u1+h1), Math.max(v0+h0,v1+h1), d1);
    }

    private static boolean overlaps(AABB a, AABB b) {
        return Math.min(a.maxX,b.maxX)-Math.max(a.minX,b.minX) > GEOMETRY_EPSILON
                && Math.min(a.maxY,b.maxY)-Math.max(a.minY,b.minY) > GEOMETRY_EPSILON
                && Math.min(a.maxZ,b.maxZ)-Math.max(a.minZ,b.minZ) > GEOMETRY_EPSILON;
    }

    private static void appendSweep(Direction side, Profile local, Profile face, List<ResourceLocation> types,
                                    Map<ResourceLocation, List<AABB>> result, double t0, double t1, int depth) {
        var boxes = new ArrayList<AABB>(types.size());
        for (var type : types) boxes.add(sweptBox(side, local.lanes().get(type), face.lanes().get(type), t0,t1));
        boolean overlap = false;
        outer: for (int i = 0; i < boxes.size(); i++) {
            for (int j = i+1; j < boxes.size(); j++) {
                if (overlaps(boxes.get(i), boxes.get(j))) { overlap = true; break outer; }
            }
        }
        // Axis rank ordering is preserved by interpolation, so exact rendered
        // sections cannot intersect. Refine collision envelopes until they also
        // separate; the depth guard bounds pathological add-on registry costs.
        if (overlap && depth < 8) {
            double mid = (t0+t1)/2;
            appendSweep(side, local, face, types, result, t0,mid,depth+1);
            appendSweep(side, local, face, types, result, mid,t1,depth+1);
            return;
        }
        for (int i = 0; i < types.size(); i++) {
            var target = result.get(types.get(i));
            if (target != null) target.add(boxes.get(i));
        }
    }

    private static List<Adapter> adapters(Direction side, Profile local, Profile face,
                                          Collection<ResourceLocation> linked, List<ResourceLocation> changing) {
        var types = List.copyOf(linked);
        var boxes = new LinkedHashMap<ResourceLocation, List<AABB>>();
        for (var type : changing) boxes.put(type, new ArrayList<>());
        // Test even the straight-through lanes when selecting subdivisions.
        for (int i = 0; i < ADAPTER_SLICES; i++) appendSweep(side, local, face, types, boxes,
                (double)i/ADAPTER_SLICES, (double)(i+1)/ADAPTER_SLICES, 0);
        var result = new ArrayList<Adapter>();
        for (var type : changing) {
            AABB inner = section(side, local.lanes().get(type), MARGIN-ADAPTER_STUB, MARGIN);
            AABB outer = section(side, face.lanes().get(type), 0, ADAPTER_STUB);
            var hitboxes = boxes.get(type);
            hitboxes.addFirst(inner);
            hitboxes.add(outer);
            result.add(new Adapter(type, side, inner, outer, hitboxes));
        }
        return result;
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

    private static List<AABB> housing(Direction side) {
        // Fixed mount and spine. The old raised center cap occupied the same
        // space as a centered single-pipe socket, so it is intentionally omitted.
        return List.of(faceBox(side, 0.375, 0.375, 0, 0.625, 0.625, BASE_DEPTH / 2),
                faceBox(side, 0.40625, 0.40625, BASE_DEPTH / 2, 0.59375, 0.59375, BASE_DEPTH),
                faceBox(side, MARGIN, 0.5 - SPINE_HALF, BASE_DEPTH,
                        1 - MARGIN, 0.5 + SPINE_HALF, SPINE_DEPTH));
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
        Geometry geometry = geometry(level, pos, installed);
        if (geometry.adapters().isEmpty()) return geometry.pipes();
        var complete = new LinkedHashMap<ResourceLocation, List<AABB>>();
        geometry.pipes().forEach((type, parts) -> complete.put(type, new ArrayList<>(parts)));
        for (var adapter : geometry.adapters()) complete.get(adapter.type()).addAll(adapter.hitboxes());
        complete.replaceAll((type, parts) -> List.copyOf(parts));
        return Collections.unmodifiableMap(complete);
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
        for (Adapter adapter : geometry.adapters())
            for (AABB box : adapter.hitboxes()) solids.add(Shapes.create(box));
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
        // At a shared slice boundary, conservative swept boxes can touch.
        // Prefer the nearest actual pipe center rather than iteration order.
        Adapter closest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Adapter adapter : geometry.adapters()) {
            if (adapter.hitboxes().stream().noneMatch(box -> hit(box, local))) continue;
            double score = adapterDistance(adapter, local);
            if (score < best) { closest = adapter; best = score; }
        }
        // Shared mounting plates and spine deliberately do not select a random pipe.
        return closest == null ? null : new Selection(closest.type(), null);
    }

    private static double adapterDistance(Adapter adapter, Vec3 point) {
        Direction side = adapter.side();
        var a = adapter.inner().getCenter();
        var b = adapter.outer().getCenter();
        double depth = switch (side.getAxis()) {
            case X -> point.x; case Y -> point.y; case Z -> point.z;
        };
        if (side.getAxisDirection() == Direction.AxisDirection.POSITIVE) depth = 1-depth;
        double t = Math.max(0, Math.min(1, (MARGIN-ADAPTER_STUB-depth)/(MARGIN-2*ADAPTER_STUB)));
        double dx = point.x-mix(a.x,b.x,t), dy = point.y-mix(a.y,b.y,t), dz = point.z-mix(a.z,b.z,t);
        return switch (side.getAxis()) {
            case X -> dy*dy+dz*dz; case Y -> dx*dx+dz*dz; case Z -> dx*dx+dy*dy;
        };
    }

    private static boolean hit(AABB box, Vec3 point) { return box.inflate(HIT_EPSILON).contains(point); }

    public static ResourceLocation at(BlockGetter level, BlockPos pos, Collection<ResourceLocation> installed, Vec3 local) {
        Selection selection = select(level, pos, installed, local);
        return selection == null ? null : selection.type();
    }
}
