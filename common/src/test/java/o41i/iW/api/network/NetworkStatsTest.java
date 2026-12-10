package o41i.iW.api.network;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Network diagnostic counters persist and merge")
class NetworkStatsTest {
    @Test
    @DisplayName("Route, endpoint, transfer, and topology counters round-trip through NBT")
    void countersRoundTrip() {
        var id=UUID.randomUUID();
        var stats=new NetworkStats(id);
        var before=new NetworkGraph.Metrics(0,0,0,0,0,0);
        var after=new NetworkGraph.Metrics(1,1,5,7,0,0);

        stats.topologyChanged();
        stats.route(11,before,after);
        stats.endpoint(13);
        stats.transfer(17,23);

        CompoundTag saved=stats.save();
        var loaded=NetworkStats.load(saved);
        assertEquals(id,loaded.save().getUUID("id"));
        assertEquals(1,loaded.save().getLong("topologyChanges"));
        assertEquals(1,loaded.save().getLong("routeCalls"));
        assertEquals(1,loaded.save().getLong("routeCacheHits"));
        assertEquals(1,loaded.save().getLong("routeSearches"));
        assertEquals(5,loaded.save().getLong("visited"));
        assertEquals(11,loaded.save().getLong("routeNanos"));
        assertEquals(7,loaded.save().getLong("pathSearchNanos"));
        assertEquals(1,loaded.save().getLong("endpointCalls"));
        assertEquals(13,loaded.save().getLong("endpointNanos"));
        assertEquals(1,loaded.save().getLong("transferCalls"));
        assertEquals(17,loaded.save().getLong("transferNanos"));
        assertEquals(23,loaded.save().getLong("transferred"));
    }

    @Test
    @DisplayName("Merging network counters combines all cumulative metrics")
    void absorbCombinesCounters() {
        var first=new NetworkStats(UUID.randomUUID());
        var second=new NetworkStats(UUID.randomUUID());
        first.route(2,new NetworkGraph.Metrics(0,0,0,0,0,0),
                new NetworkGraph.Metrics(1,0,2,3,0,0));
        second.endpoint(5);
        second.transfer(7,11);

        first.absorb(second);
        var saved=first.save();

        assertEquals(1,saved.getLong("routeCalls"));
        assertEquals(2,saved.getLong("routeNanos"));
        assertEquals(2,saved.getLong("visited"));
        assertEquals(1,saved.getLong("endpointCalls"));
        assertEquals(5,saved.getLong("endpointNanos"));
        assertEquals(1,saved.getLong("transferCalls"));
        assertEquals(7,saved.getLong("transferNanos"));
        assertEquals(11,saved.getLong("transferred"));
    }

    @Test
    @DisplayName("Zero-movement transfer timing does not record transfer activity")
    void zeroMovementDoesNotCountAsActivity() {
        var stats=new NetworkStats(UUID.randomUUID());
        stats.transfer(4,0);
        var saved=stats.save();

        assertEquals(1,saved.getLong("transferCalls"));
        assertEquals(4,saved.getLong("transferNanos"));
        assertEquals(0,saved.getLong("lastActivityMs"));
    }
}
