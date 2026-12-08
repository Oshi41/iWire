package o41i.uc.api.network;

import java.util.*;

/** Server-thread-owned graph. Dormant vertices retain topology but cannot carry transfers.
 * No Minecraft objects, chunk accesses or capability calls are performed here. */
public final class NetworkGraph<K> {
    public record Route(boolean reachable, int hops) {}
    public record Edge<K>(K a, K b) {}
    public record SavedComponent<K>(UUID id, long born, List<K> members, List<Edge<K>> edges) {}
    public record Metrics(long searches, long cacheHits, long visited, long nanos, long splits, long merges) {}
    private record Search<K>(K start, int hops, int visits) {}
    private final Map<K, Set<K>> adjacency = new HashMap<>();
    private final Map<K, Component<K>> owner = new HashMap<>();
    private final Map<UUID, Component<K>> components = new HashMap<>();
    private final Set<K> active = new HashSet<>();
    private long serial;
    private long searches, cacheHits, visited, nanos, splits, merges;
    private static final int CACHE_SOURCES = 32;
    private static final int CACHE_ENTRIES = 65536;

    private static final class Component<K> {
        final UUID id;
        final long born;
        final Set<K> members = new HashSet<>();
        final LinkedHashMap<Search<K>, Map<K,Integer>> routes = new LinkedHashMap<>(16, .75f, true);
        Component(UUID id, long born) { this.id = id; this.born = born; }
    }

    public boolean contains(K key) { return owner.containsKey(key); }
    public boolean active(K key) { return active.contains(key); }
    public UUID id(K key) { var c = owner.get(key); return c == null ? null : c.id; }
    public Set<K> keys() { return Set.copyOf(owner.keySet()); }
    public Set<K> neighbors(K key) { return Set.copyOf(adjacency.getOrDefault(key, Set.of())); }
    public Set<K> members(UUID id) { var c = components.get(id); return c == null ? Set.of() : Set.copyOf(c.members); }
    public Set<UUID> ids() { return Set.copyOf(components.keySet()); }
    public Metrics metrics() { return new Metrics(searches, cacheHits, visited, nanos, splits, merges); }

    public UUID add(K key, boolean loaded) {
        Objects.requireNonNull(key);
        if (contains(key)) { setActive(key, loaded); return id(key); }
        var c = new Component<K>(UUID.randomUUID(), ++serial);
        c.members.add(key); components.put(c.id, c); owner.put(key, c);
        adjacency.put(key, new HashSet<>());
        if (loaded) active.add(key);
        return c.id;
    }
    public boolean setActive(K key, boolean loaded) {
        var c = owner.get(key); if (c == null) return false;
        boolean changed = loaded ? active.add(key) : active.remove(key);
        if (changed) c.routes.clear();
        return changed;
    }
    public boolean connect(K a, K b) {
        if (Objects.equals(a,b) || !contains(a) || !contains(b)) return false;
        if (!adjacency.get(a).add(b)) return false;
        adjacency.get(b).add(a);
        var x = owner.get(a); var y = owner.get(b);
        x.routes.clear(); y.routes.clear();
        if (x != y) {
            // Larger wins; oldest wins equal-size ties; UUID is final deterministic tie-breaker.
            if (compare(x,y) < 0) { var tmp = x; x = y; y = tmp; }
            for (K key : y.members) { owner.put(key,x); x.members.add(key); }
            components.remove(y.id); merges++;
        }
        return true;
    }
    private int compare(Component<K> a, Component<K> b) {
        int size = Integer.compare(a.members.size(),b.members.size());
        if (size != 0) return size;
        int age = Long.compare(b.born,a.born);
        return age != 0 ? age : b.id.compareTo(a.id);
    }
    public boolean disconnect(K a, K b) {
        if (!contains(a) || !contains(b) || !adjacency.get(a).remove(b)) return false;
        adjacency.get(b).remove(a);
        var c = owner.get(a); c.routes.clear();
        // A non-bridge removal leaves the component intact.
        Set<K> reached = walk(a, b);
        if (!reached.contains(b)) split(c, reached);
        return true;
    }
    public boolean remove(K key) {
        var c = owner.remove(key); if (c == null) return false;
        var links = adjacency.remove(key); active.remove(key); c.members.remove(key); c.routes.clear();
        for (K n : links) adjacency.get(n).remove(key);
        if (c.members.isEmpty()) { components.remove(c.id); return true; }
        if (links.size() < 2) return true;
        // Only the affected component can split. Largest fragment keeps the identity.
        var pending = new HashSet<>(links); var fragments = new ArrayList<Set<K>>();
        while (!pending.isEmpty()) {
            var reached = walk(pending.iterator().next(), null);
            fragments.add(reached); pending.removeAll(reached);
        }
        if (fragments.size() > 1) repartition(c, fragments);
        return true;
    }
    private Set<K> walk(K first, K stop) {
        var seen = new HashSet<K>(); var queue = new ArrayDeque<K>();
        seen.add(first); queue.add(first);
        while (!queue.isEmpty()) {
            K key = queue.removeFirst();
            if (Objects.equals(key, stop)) return seen;
            for (K next : adjacency.get(key)) if (seen.add(next)) {
                if (Objects.equals(next, stop)) return seen;
                queue.addLast(next);
            }
        }
        return seen;
    }
    private void split(Component<K> c, Set<K> first) {
        var other = new HashSet<>(c.members); other.removeAll(first);
        repartition(c, new ArrayList<>(List.of(first, other)));
    }
    private void repartition(Component<K> c, List<Set<K>> fragments) {
        fragments.sort(Comparator.<Set<K>>comparingInt(Set::size).reversed()
                .thenComparing(fragment -> fragment.stream().map(String::valueOf).min(String::compareTo).orElse("")));
        c.members.clear(); c.members.addAll(fragments.getFirst());
        for (int i=1;i<fragments.size();i++) {
            var next = new Component<K>(UUID.randomUUID(), ++serial);
            next.members.addAll(fragments.get(i)); components.put(next.id,next);
            for (K key : next.members) owner.put(key,next);
            splits++;
        }
    }
    /** Cached bounded BFS. A visit-budget cutoff is conservative: no unverified transfer. */
    public Route route(K a, K b, int maxHops, int maxVisited) {
        if (maxHops < 0 || maxVisited < 1) throw new IllegalArgumentException("invalid search limits");
        var c = owner.get(a);
        if (c == null || c != owner.get(b) || !active(a) || !active(b)) return new Route(false,-1);
        var query = new Search<>(a,maxHops,maxVisited);
        var distances = c.routes.get(query);
        if (distances != null) cacheHits++;
        else {
            long start = System.nanoTime(); searches++;
            distances = new HashMap<>(); var queue = new ArrayDeque<K>();
            distances.put(a,0); queue.add(a);
            while (!queue.isEmpty()) {
                K key = queue.removeFirst(); int depth = distances.get(key);
                if (depth >= maxHops) continue;
                for (K next : adjacency.get(key)) {
                    if (distances.size() >= maxVisited) break;
                    if (active(next) && !distances.containsKey(next)) { distances.put(next,depth+1); queue.addLast(next); }
                }
            }
            visited += distances.size(); nanos += System.nanoTime()-start;
            // Bound memory in addition to the traversal budget.
            if (distances.size() <= CACHE_ENTRIES) {
                c.routes.put(query,distances);
                int entries = c.routes.values().stream().mapToInt(Map::size).sum();
                while (c.routes.size()>CACHE_SOURCES || entries>CACHE_ENTRIES) {
                    entries -= c.routes.remove(c.routes.keySet().iterator().next()).size();
                }
            }
        }
        Integer distance = distances.get(b); return new Route(distance != null, distance == null ? -1 : distance);
    }
    /** Persist only logical topology; loaded state and route caches are session-local. */
    public List<SavedComponent<K>> snapshot() {
        var result = new ArrayList<SavedComponent<K>>();
        for (var c : components.values()) {
            var edges = new ArrayList<Edge<K>>(); var seen = new HashSet<K>();
            for (K a : c.members) { seen.add(a); for (K b : adjacency.get(a)) if (!seen.contains(b)) edges.add(new Edge<>(a,b)); }
            result.add(new SavedComponent<>(c.id,c.born,List.copyOf(c.members),List.copyOf(edges)));
        }
        return List.copyOf(result);
    }
    /** Validate snapshots before installation; never activate an unloaded saved vertex. */
    public static <K> NetworkGraph<K> restore(List<SavedComponent<K>> saved) {
        var graph = new NetworkGraph<K>();
        for (var s : saved) {
            if (s.members().isEmpty() || graph.components.containsKey(s.id())) throw new IllegalArgumentException("invalid component");
            var c = new Component<K>(s.id(),s.born()); graph.components.put(c.id,c); graph.serial=Math.max(graph.serial,c.born);
            for (K key : s.members()) {
                if (graph.owner.putIfAbsent(Objects.requireNonNull(key),c)!=null) throw new IllegalArgumentException("duplicate vertex");
                c.members.add(key); graph.adjacency.put(key,new HashSet<>());
            }
            for (var edge : s.edges()) {
                if (Objects.equals(edge.a(),edge.b()) || !c.members.contains(edge.a()) || !c.members.contains(edge.b())) throw new IllegalArgumentException("invalid edge");
                graph.adjacency.get(edge.a()).add(edge.b()); graph.adjacency.get(edge.b()).add(edge.a());
            }
            if (graph.walk(c.members.iterator().next(),null).size()!=c.members.size()) throw new IllegalArgumentException("disconnected component");
        }
        return graph;
    }
}
