package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import o41i.uc.api.conduit.IConduit;
import o41i.uc.api.network.IConnection;
import java.util.*;

/** One instance per ServerLevel. All methods must run on its server thread. */
public final class ConduitNetworkManager {
    public record Key(BlockPos pos, ResourceLocation type) {
        public Key { pos = pos.immutable(); }
    }

    /** Adapter must only inspect the supplied loaded position and loaded neighbors. */
    public interface Access {
        Collection<IConduit> conduitsAt(ServerLevel level, BlockPos pos);
        boolean connects(IConduit from, IConduit to, Direction direction);
        Collection<IConnection<?>> connections(ConduitNetwork network, IConduit conduit,
                                               BlockPos target, Direction targetFace);
        void assign(IConduit conduit, ConduitNetwork network);
    }

    private final ServerLevel level;
    private final Access access;
    private final Map<Key, IConduit> live = new HashMap<>();
    private final Map<Key, UUID> ids = new HashMap<>();
    private final Map<Key, ConduitNetwork> networks = new HashMap<>();
    private final Set<BlockPos> dirty = new HashSet<>();
    private boolean rebuild;

    public ConduitNetworkManager(ServerLevel level, Access access) {
        this.level = level;
        this.access = access;
    }

    private boolean loaded(BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    public ConduitNetwork networkAt(BlockPos pos, ResourceLocation type) {
        return networks.get(new Key(pos, type));
    }

    /** Call after successful block state changes, including non-conduit blocks. */
    public void blockChanged(BlockPos pos) {
        dirty.add(pos.immutable());
        for (Direction side : Direction.values()) dirty.add(pos.relative(side));
    }

    /** Call after a chunk is available; positions come from its conduit block entities. */
    public void chunkLoaded(ChunkPos chunk, Collection<BlockPos> positions, CompoundTag state) {
        for (Tag entry : state.getList("members", Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) entry;
            BlockPos pos = BlockPos.of(tag.getLong("pos"));
            ResourceLocation type = ResourceLocation.tryParse(tag.getString("type"));
            if (type != null && new ChunkPos(pos).equals(chunk) && tag.hasUUID("network")) {
                ids.put(new Key(pos, type), tag.getUUID("network"));
                dirty.add(pos);
            }
        }
        for (BlockPos pos : positions) blockChanged(pos);
        rebuild = true;
    }

    /** Snapshot before unload, then call this to invalidate live objects. */
    public void chunkUnloaded(ChunkPos chunk) {
        live.keySet().removeIf(k -> new ChunkPos(k.pos()).equals(chunk));
        ids.keySet().removeIf(k -> new ChunkPos(k.pos()).equals(chunk));
        rebuild = true;
        networks.clear();
    }

    public CompoundTag chunkState(ChunkPos chunk) {
        CompoundTag result = new CompoundTag();
        ListTag members = new ListTag();
        ids.forEach((key, id) -> {
            if (!new ChunkPos(key.pos()).equals(chunk)) return;
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", key.pos().asLong());
            entry.putString("type", key.type().toString());
            entry.putUUID("network", id);
            members.add(entry);
        });
        result.put("members", members);
        return result;
    }

    /** Call at end of server-level tick. Batch changes before computing components. */
    public void tick() {
        if (!dirty.isEmpty() || rebuild) {
            Set<BlockPos> pending = Set.copyOf(dirty);
            dirty.clear();
            rebuild = false;
            for (BlockPos pos : pending) {
                if (!loaded(pos)) continue;
                Map<Key, IConduit> found = new HashMap<>();
                for (IConduit conduit : access.conduitsAt(level, pos)) {
                    found.put(new Key(pos, conduit.conduitType()), conduit);
                }
                live.keySet().removeIf(k -> k.pos().equals(pos) && !found.containsKey(k));
                ids.keySet().removeIf(k -> k.pos().equals(pos) && !found.containsKey(k));
                live.putAll(found);
            }
            live.keySet().removeIf(k -> !loaded(k.pos()));
            ids.keySet().retainAll(live.keySet());
            Map<UUID, Integer> sizes = new HashMap<>();
            ids.values().forEach(id -> sizes.merge(id, 1, Integer::sum));
            Set<Key> unseen = new HashSet<>(live.keySet());
            List<List<Key>> components = new ArrayList<>();
            while (!unseen.isEmpty()) {
                Key first = unseen.iterator().next();
                unseen.remove(first);
                ArrayDeque<Key> queue = new ArrayDeque<>();
                queue.add(first);
                List<Key> component = new ArrayList<>();
                while (!queue.isEmpty()) {
                    Key key = queue.removeFirst();
                    component.add(key);
                    for (Direction direction : Direction.values()) {
                        Key next = new Key(key.pos().relative(direction), key.type());
                        if (!unseen.contains(next) || !loaded(next.pos())) continue;
                        if (access.connects(live.get(key), live.get(next), direction)
                            && access.connects(live.get(next), live.get(key), direction.getOpposite())) {
                            unseen.remove(next);
                            queue.addLast(next);
                        }
                    }
                }
                components.add(component);
            }
            components.sort(Comparator.<List<Key>>comparingInt(List::size).reversed());
            Set<UUID> claimed = new HashSet<>();
            networks.clear();
            for (List<Key> component : components) {
                UUID id = component.stream().map(ids::get).filter(Objects::nonNull)
                    .filter(candidate -> !claimed.contains(candidate)).distinct()
                    .max(Comparator.<UUID>comparingInt(candidate -> sizes.getOrDefault(candidate, 0))
                        .thenComparing(Comparator.naturalOrder())).orElseGet(UUID::randomUUID);
                claimed.add(id);
                ConduitNetwork network = new ConduitNetwork(id, component.stream().map(live::get).toList());
                for (Key key : component) {
                    ids.put(key, id);
                    networks.put(key, network);
                    access.assign(live.get(key), network);
                }
                List<IConnection<?>> connections = new ArrayList<>();
                for (Key key : component) {
                    IConduit conduit = live.get(key);
                    for (Direction side : Direction.values()) {
                        BlockPos target = key.pos().relative(side);
                        Collection<IConnection<?>> adjacent = loaded(target)
                                ? access.connections(network, conduit, target, side.getOpposite())
                                : List.of();
                        if (conduit instanceof o41i.uc.api.conduit.ConduitPart part) {
                            part.publishConnectionAvailability(side, !adjacent.isEmpty());
                        } else {
                            conduit.connectionAvailable(side, !adjacent.isEmpty());
                        }
                        connections.addAll(adjacent);
                    }
                }
                network.connections(connections);
            }
        }

        Set<ConduitNetwork> currentNetworks = new HashSet<>(networks.values());
        for (ConduitNetwork network : currentNetworks) ConduitTransfer.transfer(network);
        for (IConduit conduit : live.values()) conduit.finishTransferTick();
        if (level.getGameTime() % 20 == 0) {
            for (IConduit conduit : live.values()) {
                conduit.finishTransferWindow();
                conduit.publishTransferRate();
            }
        }
    }
}
