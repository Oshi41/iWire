package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import o41i.uc.Constants;
import o41i.uc.api.conduit.*;
import o41i.uc.platform.Services;
import java.util.*;

/**
 * One per ServerLevel. World reads, topology mutations and resource commits stay on the server thread.
 */
public final class ConduitNetworkManager {
    public record Key(BlockPos pos, ResourceLocation type) {
        public Key {
            pos = pos.immutable();
            Objects.requireNonNull(type);
        }
    }

    public interface Access {
        Collection<IConduit> conduitsAt(ServerLevel level, BlockPos pos);

        boolean connects(IConduit from, IConduit to, Direction direction);

        Collection<IConnection<?>> connections(ConduitNetwork network, IConduit conduit, BlockPos target, Direction targetFace);

        void assign(IConduit conduit, ConduitNetwork network);
    }

    private static final Comparator<Key> KEY_ORDER = Comparator.comparingLong((Key k) -> k.pos().asLong()).thenComparing(k -> k.type().toString());
    private final ServerLevel level;
    private final Access access;
    private final NetworkSavedData saved;
    private final NetworkGraph<Key> graph;
    private final NetworkSettings settings;
    private final Map<Key, IConduit> live = new HashMap<>();
    private final Map<UUID, ConduitNetwork> networks = new HashMap<>();
    private final Map<BlockPos, Set<Key>> knownAt = new HashMap<>();
    private final Map<ChunkPos, Set<BlockPos>> watched = new HashMap<>();
    private final Map<ChunkPos, Boolean> observed = new HashMap<>();
    private final Set<ChunkPos> unloading = new HashSet<>();
    private final Map<Key, EnumSet<Direction>> endpointFaces = new HashMap<>();
    private final Map<Key, EnumSet<Direction>> endpointDirty = new HashMap<>();
    private final Set<BlockPos> dirty = new HashSet<>();
    private final Set<UUID> changedNetworks = new HashSet<>();
    private long nextErrorLog;

    public ConduitNetworkManager(ServerLevel level, Access access) {
        this.level = level;
        this.access = access;
        saved = level.getDataStorage().computeIfAbsent(NetworkSavedData.FACTORY, "universal_conduits_networks");
        graph = saved.graph;
        settings = Services.PLATFORM.getNetworkSettings();
        for (Key k : graph.keys()) {
            index(k);
            dirty.add(k.pos());
        }
    }

    private boolean loaded(ChunkPos c) {
        return !unloading.contains(c) && level.getChunkSource().getChunkNow(c.x, c.z) != null;
    }

    private boolean loaded(BlockPos p) {
        return loaded(new ChunkPos(p));
    }

    private static Set<ChunkPos> nearbyChunks(BlockPos p) {
        var result = new HashSet<ChunkPos>();
        result.add(new ChunkPos(p));
        for (Direction d : Direction.values()) result.add(new ChunkPos(p.relative(d)));
        return result;
    }

    private void index(Key k) {
        var keys = knownAt.computeIfAbsent(k.pos(), p -> new HashSet<>());
        boolean first = keys.isEmpty();
        keys.add(k);
        if (first) for (var c : nearbyChunks(k.pos())) {
            watched.computeIfAbsent(c, x -> new HashSet<>()).add(k.pos());
            // No initial observed value: first tick performs a reconciliation even if dormant.
        }
    }

    private void unindex(Key k) {
        var keys = knownAt.get(k.pos());
        if (keys == null) return;
        keys.remove(k);
        if (!keys.isEmpty()) return;
        knownAt.remove(k.pos());
        for (var c : nearbyChunks(k.pos())) {
            var positions = watched.get(c);
            if (positions != null) {
                positions.remove(k.pos());
                if (positions.isEmpty()) {
                    watched.remove(c);
                    observed.remove(c);
                    unloading.remove(c);
                }
            }
        }
    }

    public ConduitNetwork networkAt(BlockPos pos, ResourceLocation type) {
        return networks.get(graph.id(new Key(pos, type)));
    }

    public CompoundTag networkStats(BlockPos pos, ResourceLocation type) {
        var id = graph.id(new Key(pos, type));
        if (id == null) return new CompoundTag();
        var tag = stats(id).save();
        var n = networks.get(id);
        tag.putInt("members", graph.members(id).size());
        tag.putInt("loadedMembers", n == null ? 0 : n.conduits().size());
        tag.putInt("connections", n == null ? 0 : n.connections().size());
        tag.putInt("maxPathHops", settings.maxPathHops());
        tag.putBoolean("experimentalTransfers", settings.enableExperimentalTransfers());
        return tag;
    }

    private NetworkStats stats(UUID id) {
        return saved.stats.computeIfAbsent(id, NetworkStats::new);
    }

    private void touch(UUID id) {
        if (id != null) {
            changedNetworks.add(id);
            saved.setDirty();
        }
    }

    private void queue(BlockPos p) {
        dirty.add(p.immutable());
        for (Direction d : Direction.values()) dirty.add(p.relative(d));
    }

    /**
     * Ignore unrelated block events before adding work. Coalesce all relevant changes for this tick.
     */
    public void blockChanged(BlockPos pos) {
        boolean relevant = knownAt.containsKey(pos);
        if (!relevant) for (Direction d : Direction.values())
            if (knownAt.containsKey(pos.relative(d))) {
                relevant = true;
                break;
            }
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (!relevant && chunk != null && chunk.getBlockState(pos).hasBlockEntity() && !access.conduitsAt(level, pos).isEmpty())
            relevant = true;
        if (!relevant) return;
        queue(pos);
        for (var k : knownAt.getOrDefault(pos, Set.of()))
            endpointDirty.computeIfAbsent(k, x -> EnumSet.noneOf(Direction.class)).addAll(EnumSet.allOf(Direction.class));
        for (Direction d : Direction.values()) {
            var neighborPos = pos.relative(d);
            for (var k : knownAt.getOrDefault(neighborPos, Set.of()))
                endpointDirty.computeIfAbsent(k, x -> EnumSet.noneOf(Direction.class)).add(d.getOpposite());
        }
    }

    /**
     * Compatibility entry points. The manager also watches chunk availability without force-loading.
     */
    public void chunkLoaded(ChunkPos chunk, Collection<BlockPos> positions, CompoundTag state) {
        unloading.remove(chunk);
        for (var p : positions) queue(p);
        for (var p : watched.getOrDefault(chunk, Set.of())) queue(p);
    }

    public void chunkUnloaded(ChunkPos chunk) {
        if (watched.containsKey(chunk)) unloading.add(chunk);
        for (var p : watched.getOrDefault(chunk, Set.of())) queue(p);
    }

    public CompoundTag chunkState(ChunkPos chunk) {
        var tag = new CompoundTag();
        var list = new net.minecraft.nbt.ListTag();
        for (var p : watched.getOrDefault(chunk, Set.of()))
            if (new ChunkPos(p).equals(chunk)) for (var k : knownAt.getOrDefault(p, Set.of())) {
                var t = new CompoundTag();
                t.putLong("pos", p.asLong());
                t.putString("type", k.type().toString());
                t.putUUID("network", graph.id(k));
                list.add(t);
            }
        tag.put("members", list);
        return tag;
    }

    private void pollChunks() {
        for (var entry : watched.entrySet()) {
            var chunk = entry.getKey();
            boolean present = level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
            if (!present)
                unloading.remove(chunk); // a subsequent observed load can recover even if a callback is missed
            boolean now = present && !unloading.contains(chunk);
            Boolean before = observed.put(chunk, now);
            if (before == null || before != now) for (var p : entry.getValue()) queue(p);
        }
    }

    private void suspend(Key k) {
        var prev = live.remove(k);
        if (prev != null) access.assign(prev, null);
        endpointFaces.remove(k);
        endpointDirty.remove(k);
        if (graph.setActive(k, false)) touch(graph.id(k));
    }

    private void remove(Key k) {
        var id = graph.id(k);
        var neighbors = graph.neighbors(k);
        suspend(k);
        graph.remove(k);
        unindex(k);
        touch(id);
        for (var neighbor : neighbors) touch(graph.id(neighbor));
    }

    private void merge(Key a, Key b) {
        var x = graph.id(a);
        var y = graph.id(b);
        if (!graph.connect(a, b)) return;
        var winner = graph.id(a);
        touch(winner);
        if (!Objects.equals(x, y)) {
            var loser = winner.equals(x) ? y : x;
            var old = saved.stats.remove(loser);
            if (old != null) stats(winner).absorb(old);
            touch(loser);
        }
    }

    private Set<Key> reconcile() {
        if (dirty.isEmpty()) return Set.of();
        var pending = dirty.stream().sorted(Comparator.comparingLong(BlockPos::asLong)).toList();
        dirty.clear();
        var affected = new HashSet<Key>();
        for (var p : pending) {
            var old = new HashSet<>(knownAt.getOrDefault(p, Set.of()));
            if (!loaded(p)) {
                for (var k : old) suspend(k);
                continue;
            }
            var found = new HashMap<Key, IConduit>();
            for (var c : access.conduitsAt(level, p)) found.put(new Key(p, c.conduitType()), c);
            for (var k : old) if (!found.containsKey(k)) remove(k);
            for (var k : found.keySet().stream().sorted(KEY_ORDER).toList()) {
                var c = found.get(k);
                var before = live.put(k, c);
                if (!graph.contains(k)) {
                    graph.add(k, true);
                    index(k);
                    touch(graph.id(k));
                } else if (graph.setActive(k, true)) touch(graph.id(k));
                if (before != c) {
                    if (before != null) access.assign(before, null);
                    touch(graph.id(k));
                }
                endpointDirty.computeIfAbsent(k, x -> EnumSet.noneOf(Direction.class)).addAll(EnumSet.allOf(Direction.class));
                affected.add(k);
            }
        }
        // Add newly valid edges first; then remove obsolete edges. Dormant edges are preserved.
        var ordered = affected.stream().sorted(KEY_ORDER).toList();
        for (var k : ordered)
            for (Direction d : Direction.values()) {
                var n = new Key(k.pos().relative(d), k.type());
                var other = live.get(n);
                if (other != null && access.connects(live.get(k), other, d)) merge(k, n);
            }
        for (var k : ordered)
            for (Direction d : Direction.values()) {
                var n = new Key(k.pos().relative(d), k.type());
                var other = live.get(n);
                if (other != null && !access.connects(live.get(k), other, d) && graph.disconnect(k, n)) {
                    touch(graph.id(k));
                    touch(graph.id(n));
                }
            }
        updateViews();
        return affected;
    }

    private void updateViews() {
        for (var id : changedNetworks) {
            var members = graph.members(id);
            if (members.isEmpty()) {
                networks.remove(id);
                saved.stats.remove(id);
                continue;
            }
            var parts = members.stream().sorted(KEY_ORDER).map(live::get).filter(Objects::nonNull).toList();
            stats(id).topologyChanged();
            if (parts.isEmpty()) {
                networks.remove(id);
                continue;
            }
            var network = networks.computeIfAbsent(id, x -> new ConduitNetwork(x, parts));
            network.conduits(parts);
            var type = parts.getFirst().conduitType();
            network.route((a, b) -> route(id, new Key(a.pos().relative(a.direction()), type), new Key(b.pos().relative(b.direction()), type)));
            for (var c : parts) access.assign(c, network);
        }
        changedNetworks.clear();
    }

    private boolean route(UUID id, Key a, Key b) {
        long start = System.nanoTime();
        var before = graph.metrics();
        var result = graph.route(a, b, settings.maxPathHops(), settings.maxVisited());
        stats(id).route(System.nanoTime() - start, before, graph.metrics());
        return result.reachable();
    }

    private void availability(IConduit c, Direction side, boolean value) {
        if (c instanceof ConduitPart part) part.publishConnectionAvailability(side, value);
        else c.connectionAvailable(side, value);
    }

    private void reportFailure(RuntimeException e) {
        long tick = level.getGameTime();
        if (tick >= nextErrorLog) {
            nextErrorLog = tick + 200;
            Constants.LOG.error("Conduit capability operation failed; inspect endpoint and adapter", e);
        }
    }

    private void updateEndpoints(Set<Key> changed) {
        var current = new HashMap<UUID, List<IConnection<?>>>();
        for (var network : networks.values())
            current.put(network.id(), new ArrayList<>(network.connections()));
        for (var entry : live.entrySet()) {
            var k = entry.getKey();
            var c = entry.getValue();
            var id = graph.id(k);
            var network = networks.get(id);
            if (network == null) continue;
            var known = endpointFaces.computeIfAbsent(k, x -> EnumSet.noneOf(Direction.class));
            var dirty = endpointDirty.remove(k);
            var directions = changed.contains(k) ? EnumSet.allOf(Direction.class) :
                    dirty == null ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(dirty);
            for (var side : directions) {
                var target = k.pos().relative(side);
                Collection<IConnection<?>> found = List.of();
                if (loaded(target)) {
                    long scanStart = System.nanoTime();
                    try {
                        found = access.connections(network, c, target, side.getOpposite());
                    } catch (RuntimeException e) {
                        reportFailure(e);
                    } finally {
                        stats(id).endpoint(System.nanoTime() - scanStart);
                    }
                }
                var connections = current.computeIfAbsent(id, x -> new ArrayList<>());
                connections.removeIf(connection -> connection.pos().equals(target) && connection.direction().equals(side.getOpposite()));
                boolean available = !found.isEmpty();
                if (available) {
                    known.add(side);
                    connections.addAll(found);
                } else known.remove(side);
                availability(c, side, available);
            }
        }
        // Capabilities are only retained until the next level tick; stale wrappers cannot survive unload/replacement.
        for (var n : networks.values()) n.connections(current.getOrDefault(n.id(), List.of()));
    }

    public void tick() {
        pollChunks();
        var changed = reconcile();
        updateEndpoints(changed);
        if (settings.enableExperimentalTransfers()) for (var n : networks.values()) {
            if (n.connections().isEmpty()) continue;
            long start = System.nanoTime();
            try {
                ConduitTransfer.transfer(n);
            } catch (RuntimeException e) {
                reportFailure(e);
            } finally {
                stats(n.id()).transfer(System.nanoTime() - start, n.takeTransferred());
            }
        }
        for (var c : live.values()) c.finishTransferTick();
        if (level.getGameTime() % 20 == 0) for (var c : live.values()) {
            c.finishTransferWindow();
            c.publishTransferRate();
        }
        if (level.getGameTime() % settings.flushTicks() == 0 && !networks.isEmpty()) saved.setDirty();
    }
}
