package o41i.iW.api.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.iW.api.Api;
import o41i.iW.api.capability.INetworkLevel;
import o41i.iW.api.wire.*;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class WireBlockEntity extends BlockEntity implements IWireHost {
    private final Map<ResourceLocation, IWire> wires = new LinkedHashMap<>();
    private final Map<ResourceLocation, Long> transferRates = new LinkedHashMap<>();
    private boolean initialNetworkScan = true;

    public WireBlockEntity(BlockPos pos, BlockState state) {
        super(Api.WIRE_BLOCK_ENTITY.value(), pos, state);
    }

    public Set<ResourceLocation> types() {
        return Set.copyOf(wires.keySet());
    }

    public boolean contains(ResourceLocation type) { return types().contains(type); }

    public long transferRate(ResourceLocation type) {
        return transferRates.getOrDefault(type, 0L);
    }

    public boolean toggleWireConnection(ResourceLocation type, Direction direction) {
        if (!(level instanceof ServerLevel serverLevel) || isRemoved()) return false;
        IWire wire = wires.get(type);
        if (wire == null) return false;
        BlockPos neighborPos = worldPosition.relative(direction);
        if (!serverLevel.hasChunkAt(neighborPos)) return false;
        if (!(serverLevel.getBlockEntity(neighborPos) instanceof WireBlockEntity neighbor)) return false;
        IWire neighborWire = neighbor.wires.get(type);
        if (neighborWire == null) return false;

        boolean disconnected = !(wire.connectionDisconnected(direction)
                || neighborWire.connectionDisconnected(direction.getOpposite()));
        wire.connectionDisconnected(direction, disconnected);
        neighborWire.connectionDisconnected(direction.getOpposite(), disconnected);
        changed();
        neighbor.changed();
        return true;
    }

    public void publishTransferRate(ResourceLocation type, long rate) {
        if (transferRates.getOrDefault(type, 0L) == rate) return;
        transferRates.put(type, rate);
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public void publishConnectionAvailability(ResourceLocation type, Direction direction, boolean available) {
        IWire wire = wires.get(type);
        if (wire == null || wire.connectionAvailable(direction) == available) return;
        wire.connectionAvailable(direction, available);
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override public Collection<IWire> getWires() {
        return List.copyOf(wires.values());
    }

    public boolean addPart(ResourceLocation type) {
        return type != null && addWire(new WirePart(this, type));
    }

    public boolean addWire(IWire wire) {
        var type = wire.wireType();
        if (!(level instanceof ServerLevel) || isRemoved() || type == null
                || !Api.WIRE_TYPES_REGISTRY.containsKey(type)
                || wires.containsKey(type) || !worldPosition.equals(wire.pos())
                || wire.getLevel() != level) return false;
        wires.put(type, wire);
        changed();
        return true;
    }

    public void removeWire(ResourceLocation type) { removePart(type); }

    /** The caller is responsible for returning the removed part's item. */
    public boolean removePart(ResourceLocation type) {
        if (!(level instanceof ServerLevel) || isRemoved()) return false;
        var removed = wires.remove(type);
        if (removed == null) return false;
        if (wires.isEmpty() && !level.removeBlock(worldPosition, false)) {
            wires.put(type, removed);
            return false;
        }
        if (level instanceof ServerLevel serverLevel) {
            for (Direction direction : Direction.values()) {
                BlockPos neighborPos = worldPosition.relative(direction);
                if (!serverLevel.hasChunkAt(neighborPos)
                        || !(serverLevel.getBlockEntity(neighborPos)
                        instanceof WireBlockEntity neighbor)) continue;
                IWire adjacent = neighbor.wires.get(type);
                if (adjacent == null || !adjacent.connectionDisconnected(direction.getOpposite())) continue;
                adjacent.connectionDisconnected(direction.getOpposite(), false);
                neighbor.changed();
            }
        }
        removed.network = null;
        if (!isRemoved()) changed(); else notifyNetwork();
        return true;
    }

    private void changed() {
        setChanged();
        notifyNetwork();
        if (level != null) {
            var state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
            // Neighbor arms depend on the presence of this exact type.
            level.updateNeighborsAt(worldPosition, state.getBlock());
        }
    }

    private void notifyNetwork() {
        if (level instanceof ServerLevel serverLevel) {
            ((INetworkLevel) serverLevel).getNetworkManager().blockChanged(worldPosition);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WireBlockEntity host) {
        if (host.initialNetworkScan) {
            host.initialNetworkScan = false;
            host.changed();
        }
    }

    @Override public void setRemoved() {
        for (IWire wire : wires.values()) wire.network = null;
        notifyNetwork();
        super.setRemoved();
    }

    @Override public void clearRemoved() {
        super.clearRemoved();
        initialNetworkScan = true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        var parts = new ListTag();
        for (var wire : wires.values()) {
            var entry = new CompoundTag();
            entry.putString("type", wire.wireType().toString());
            entry.putString("side", wire.side.getName());
            entry.putString("redstone", wire.redstone.name());
            entry.putInt("priority", wire.priority);
            var modes = new CompoundTag();
            for (Direction direction : Direction.values()) {
                modes.putString(direction.getName(), wire.connectionMode(direction).name());
                modes.putBoolean(direction.getName() + "Available", wire.connectionAvailable(direction));
                modes.putBoolean(direction.getName() + "Disconnected", wire.connectionDisconnected(direction));
            }
            entry.put("connectionModes", modes);
            parts.add(entry);
        }
        tag.put("parts", parts);
        var rates = new CompoundTag();
        transferRates.forEach((type, rate) -> rates.putLong(type.toString(), rate));
        tag.put("transferRates", rates);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (var wire : wires.values()) wire.network = null;
        wires.clear();
        transferRates.clear();
        if (tag.contains("parts", Tag.TAG_LIST)) {
            for (Tag value : tag.getList("parts", Tag.TAG_COMPOUND)) {
                var entry = (CompoundTag) value;
                var id = ResourceLocation.tryParse(entry.getString("type"));
                if (id == null || wires.containsKey(id)) continue;
                var part = new WirePart(this, id);
                var side = Direction.byName(entry.getString("side"));
                if (side != null) part.side = side;
                if (entry.contains("connectionModes", Tag.TAG_COMPOUND)) {
                    CompoundTag modes = entry.getCompound("connectionModes");
                    for (Direction direction : Direction.values()) {
                        if (!modes.contains(direction.getName(), Tag.TAG_STRING)) continue;
                        try {
                            part.connectionMode(direction, ConnectionMode.valueOf(modes.getString(direction.getName())));
                        } catch (IllegalArgumentException ignored) {}
                        part.connectionAvailable(direction, modes.getBoolean(direction.getName() + "Available"));
                        part.connectionDisconnected(direction, modes.getBoolean(direction.getName() + "Disconnected"));
                    }
                } else if (entry.contains("mode", Tag.TAG_STRING)) {
                    ConnectionMode legacyMode = switch (entry.getString("mode")) {
                        case "EXTRACT" -> ConnectionMode.IMPORT;
                        case "INSERT" -> ConnectionMode.EXPORT;
                        default -> ConnectionMode.NONE;
                    };
                    for (Direction direction : Direction.values()) part.connectionMode(direction, legacyMode);
                }
                try { part.redstone = RedstoneMode.valueOf(entry.getString("redstone")); } catch (IllegalArgumentException ignored) {}
                part.priority = entry.getInt("priority");
                wires.put(id, part);
            }
        }
        if (tag.contains("transferRates", Tag.TAG_COMPOUND)) {
            CompoundTag rates = tag.getCompound("transferRates");
            for (String key : rates.getAllKeys()) {
                var type = ResourceLocation.tryParse(key);
                if (type != null) transferRates.put(type, rates.getLong(key));
            }
        }
        initialNetworkScan = true;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
