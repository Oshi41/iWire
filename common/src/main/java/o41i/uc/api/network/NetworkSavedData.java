package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;
import o41i.uc.Constants;
import java.util.*;

/** Per-dimension NBT. Live block entities and capability wrappers are never serialized. */
final class NetworkSavedData extends SavedData {
    static final Factory<NetworkSavedData> FACTORY = new Factory<>(NetworkSavedData::new, NetworkSavedData::load, null);
    NetworkGraph<ConduitNetworkManager.Key> graph = new NetworkGraph<>();
    final Map<UUID,NetworkStats> stats = new HashMap<>();
    private static CompoundTag key(ConduitNetworkManager.Key k) {
        var t=new CompoundTag(); t.putLong("pos",k.pos().asLong()); t.putString("type",k.type().toString()); return t;
    }
    private static ConduitNetworkManager.Key key(CompoundTag t) {
        return new ConduitNetworkManager.Key(BlockPos.of(t.getLong("pos")),Objects.requireNonNull(ResourceLocation.tryParse(t.getString("type"))));
    }
    static NetworkSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data=new NetworkSavedData();
        if (tag.getInt("schema")!=1) { Constants.LOG.error("Unknown Universal Conduits network save schema: {}",tag.getInt("schema")); return data; }
        try {
            var saved=new ArrayList<NetworkGraph.SavedComponent<ConduitNetworkManager.Key>>();
            for (Tag raw : tag.getList("components",Tag.TAG_COMPOUND)) {
                var c=(CompoundTag)raw; var members=new ArrayList<ConduitNetworkManager.Key>();
                var edges=new ArrayList<NetworkGraph.Edge<ConduitNetworkManager.Key>>();
                for (Tag v:c.getList("members",Tag.TAG_COMPOUND)) members.add(key((CompoundTag)v));
                for (Tag v:c.getList("edges",Tag.TAG_COMPOUND)) { var e=(CompoundTag)v; var a=key(e.getCompound("a")); var b=key(e.getCompound("b"));
                    if (!a.type().equals(b.type()) || a.pos().distManhattan(b.pos())!=1) throw new IllegalArgumentException("non-adjacent conduit edge");
                    edges.add(new NetworkGraph.Edge<>(a,b)); }
                saved.add(new NetworkGraph.SavedComponent<>(c.getUUID("id"),c.getLong("born"),members,edges));
            }
            data.graph=NetworkGraph.restore(saved);
            for (Tag raw:tag.getList("stats",Tag.TAG_COMPOUND)) { var t=(CompoundTag)raw; if(t.hasUUID("id")) data.stats.put(t.getUUID("id"),NetworkStats.load(t)); }
            data.stats.keySet().retainAll(data.graph.ids());
        } catch (RuntimeException e) {
            Constants.LOG.error("Universal Conduits saved topology could not be restored; loaded conduits will be rediscovered",e);
            data.graph=new NetworkGraph<>(); data.stats.clear();
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("schema",1); var components=new ListTag(); var metrics=new ListTag();
        for (var c:graph.snapshot()) {
            var t=new CompoundTag(); t.putUUID("id",c.id()); t.putLong("born",c.born()); var members=new ListTag(); var edges=new ListTag();
            for (var k:c.members()) members.add(key(k));
            for (var e:c.edges()) { var edge=new CompoundTag(); edge.put("a",key(e.a())); edge.put("b",key(e.b())); edges.add(edge); }
            t.put("members",members); t.put("edges",edges); components.add(t);
        }
        for (var s:stats.values()) metrics.add(s.save());
        tag.put("components",components); tag.put("stats",metrics); return tag;
    }
}
