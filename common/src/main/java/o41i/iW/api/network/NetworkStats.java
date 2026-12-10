package o41i.iW.api.network;

import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

/** Cumulative metrics, owned by the level thread; wall times are epoch milliseconds. */
public final class NetworkStats {
    private final UUID id;
    private long created = System.currentTimeMillis();
    private long lastActivity, routeCalls, routeNanos, routeCacheHits, routeSearches, visited,
            transferCalls, transferNanos, transferred, topologyChanges, endpointCalls, endpointNanos, pathSearchNanos;
    public NetworkStats(UUID id) { this.id = id; }
    void topologyChanged() { topologyChanges++; lastActivity=System.currentTimeMillis(); }
    void route(long elapsed, NetworkGraph.Metrics before, NetworkGraph.Metrics after) {
        routeCalls++; routeNanos+=elapsed; routeCacheHits+=after.cacheHits()-before.cacheHits();
        routeSearches+=after.searches()-before.searches(); visited+=after.visited()-before.visited();
        pathSearchNanos+=after.nanos()-before.nanos();
        lastActivity=System.currentTimeMillis();
    }
    void endpoint(long elapsed) { endpointCalls++; endpointNanos+=elapsed; }
    void transfer(long elapsed, long amount) {
        transferCalls++; transferNanos+=elapsed; transferred+=amount;
        if (amount>0) lastActivity=System.currentTimeMillis();
    }
    void absorb(NetworkStats other) {
        lastActivity=Math.max(lastActivity,other.lastActivity); routeCalls+=other.routeCalls;
        routeNanos+=other.routeNanos; routeCacheHits+=other.routeCacheHits; routeSearches+=other.routeSearches;
        visited+=other.visited; transferCalls+=other.transferCalls; transferNanos+=other.transferNanos;
        transferred+=other.transferred; topologyChanges+=other.topologyChanges;
        endpointCalls+=other.endpointCalls; endpointNanos+=other.endpointNanos; pathSearchNanos+=other.pathSearchNanos;
    }
    public CompoundTag save() {
        var t=new CompoundTag(); t.putUUID("id",id); t.putLong("createdMs",created); t.putLong("lastActivityMs",lastActivity);
        t.putLong("routeCalls",routeCalls); t.putLong("routeNanos",routeNanos); t.putLong("routeCacheHits",routeCacheHits);
        t.putLong("routeSearches",routeSearches); t.putLong("visited",visited); t.putLong("transferCalls",transferCalls);
        t.putLong("transferNanos",transferNanos); t.putLong("transferred",transferred); t.putLong("topologyChanges",topologyChanges);
        t.putLong("endpointCalls",endpointCalls); t.putLong("endpointNanos",endpointNanos); t.putLong("pathSearchNanos",pathSearchNanos); return t;
    }
    static NetworkStats load(CompoundTag t) {
        var s=new NetworkStats(t.getUUID("id")); s.created=t.getLong("createdMs"); s.lastActivity=t.getLong("lastActivityMs");
        s.routeCalls=t.getLong("routeCalls"); s.routeNanos=t.getLong("routeNanos"); s.routeCacheHits=t.getLong("routeCacheHits");
        s.routeSearches=t.getLong("routeSearches"); s.visited=t.getLong("visited"); s.transferCalls=t.getLong("transferCalls");
        s.transferNanos=t.getLong("transferNanos"); s.transferred=t.getLong("transferred"); s.topologyChanges=t.getLong("topologyChanges");
        s.endpointCalls=t.getLong("endpointCalls"); s.endpointNanos=t.getLong("endpointNanos"); s.pathSearchNanos=t.getLong("pathSearchNanos"); return s;
    }
}
