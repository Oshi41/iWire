package o41i.uc.impl.multipart;

import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import o41i.uc.api.conduit.IConduitType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server-authoritative multipart contents of one conduit block. Keys are stable
 * registry names rather than ordinals (registry order is not a save format).
 * Unknown keys remain in NBT so removing a mod does not destroy its conduits.
 */
public final class ConduitParts {
    private static final String PARTS = "Parts";
    private static final String TYPE = "Type";
    private static final String CONNECTIONS = "Connections";
    private final Map<ResourceLocation, Integer> parts = new LinkedHashMap<>();

    public boolean contains(ResourceLocation id) { return parts.containsKey(id); }
    public int size() { return parts.size(); }
    public boolean isEmpty() { return parts.isEmpty(); }
    public Set<ResourceLocation> types() { return Collections.unmodifiableSet(parts.keySet()); }
    public int connections(ResourceLocation id) { return parts.getOrDefault(id, 0); }

    /** Each registered conduit type may occupy the block at most once. */
    public boolean add(ResourceLocation id, Registry<IConduitType> registry) {
        if (id == null || registry.get(id) == null || parts.containsKey(id)) return false;
        // No fixed cap: every type registered by any participating mod can fit.
        parts.put(id, 0);
        return true;
    }

    public boolean remove(ResourceLocation id) { return parts.remove(id) != null; }

    public boolean setConnection(ResourceLocation id, Direction direction, boolean enabled) {
        Integer old = parts.get(id);
        if (old == null) return false;
        int flag = 1 << direction.get3DDataValue();
        int next = enabled ? old | flag : old & ~flag;
        if (old == next) return false;
        parts.put(id, next);
        return true;
    }

    public boolean isConnected(ResourceLocation id, Direction direction) {
        return (connections(id) & (1 << direction.get3DDataValue())) != 0;
    }

    public int color(ResourceLocation id, Registry<IConduitType> registry) {
        IConduitType type = registry.get(id);
        return type == null ? 0x777777 : type.color() & 0xFFFFFF;
    }

    public void read(CompoundTag root) {
        parts.clear();
        ListTag list = root.getList(PARTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(entry.getString(TYPE));
            if (id != null) parts.putIfAbsent(id, entry.getInt(CONNECTIONS) & 63);
        }
    }

    public void write(CompoundTag root) {
        ListTag list = new ListTag();
        for (var entry : parts.entrySet()) {
            CompoundTag compound = new CompoundTag();
            compound.putString(TYPE, entry.getKey().toString());
            compound.putInt(CONNECTIONS, entry.getValue());
            list.add(compound);
        }
        root.put(PARTS, list);
    }

    /** Deterministic order on clients, unaffected by hash iteration order. */
    public List<ResourceLocation> orderedTypes() {
        List<ResourceLocation> ids = new ArrayList<>(parts.keySet());
        ids.sort(ResourceLocation::compareTo);
        return ids;
    }
}
