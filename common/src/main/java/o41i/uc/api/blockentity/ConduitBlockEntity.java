package o41i.uc.api.blockentity;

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
import o41i.uc.Constants;
import o41i.uc.api.Api;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.capability.INetworkLevel;
import o41i.uc.api.conduit.*;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ConduitBlockEntity extends BlockEntity implements IConduitHost {
    private final Map<ResourceLocation, IConduit> conduits = new LinkedHashMap<>();
    private boolean initialNetworkScan = true;
    private boolean legacyRead;

    public ConduitBlockEntity(BlockPos pos, BlockState state) {
        super(Api.CONDUIT_BLOCK_ENTITY.value(), pos, state);
    }

    private void readLegacyState() {
        if (legacyRead) return;
        legacyRead = true;
        var state = getBlockState();
        if (state.getValue(MultipartConduitBlock.ITEM)) addLegacy("items");
        if (state.getValue(MultipartConduitBlock.FLUID)) addLegacy("fluids");
        if (state.getValue(MultipartConduitBlock.ENERGY)) addLegacy("energy");
    }

    private void addLegacy(String path) {
        var id = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path);
        conduits.computeIfAbsent(id, key -> new ConduitPart(this, key));
    }

    public Set<ResourceLocation> types() {
        readLegacyState();
        return Set.copyOf(conduits.keySet());
    }

    public boolean contains(ResourceLocation type) { return types().contains(type); }

    @Override public Collection<IConduit> getConduits() {
        readLegacyState();
        return List.copyOf(conduits.values());
    }

    public boolean addPart(ResourceLocation type) {
        return type != null && addConduit(new ConduitPart(this, type));
    }

    public boolean addConduit(IConduit conduit) {
        readLegacyState();
        var type = conduit.conduitType();
        if (!(level instanceof ServerLevel) || isRemoved() || type == null
                || !Api.CONDUIT_TYPES_REGISTRY.containsKey(type)
                || conduits.containsKey(type) || !worldPosition.equals(conduit.pos())
                || conduit.getLevel() != level) return false;
        conduits.put(type, conduit);
        changed();
        return true;
    }

    public void removeConduit(ResourceLocation type) { removePart(type); }

    /** The caller is responsible for returning the removed part's item. */
    public boolean removePart(ResourceLocation type) {
        readLegacyState();
        if (!(level instanceof ServerLevel) || isRemoved()) return false;
        var removed = conduits.remove(type);
        if (removed == null) return false;
        if (conduits.isEmpty() && !level.removeBlock(worldPosition, false)) {
            conduits.put(type, removed);
            return false;
        }
        removed.network = null;
        if (!isRemoved()) changed(); else notifyNetwork();
        return true;
    }

    private void changed() {
        setChanged();
        notifyNetwork();
        if (level != null) {
            // Legacy properties are migration inputs only; NBT is authoritative.
            var state = getBlockState();
            var next = state.setValue(MultipartConduitBlock.ITEM, false)
                    .setValue(MultipartConduitBlock.FLUID, false)
                    .setValue(MultipartConduitBlock.ENERGY, false);
            if (next != state) level.setBlock(worldPosition, next, Block.UPDATE_ALL);
            level.sendBlockUpdated(worldPosition, next, next, Block.UPDATE_ALL);
            // Neighbor arms depend on the presence of this exact type.
            level.updateNeighborsAt(worldPosition, next.getBlock());
        }
    }

    private void notifyNetwork() {
        if (level instanceof ServerLevel serverLevel) {
            ((INetworkLevel) serverLevel).getNetworkManager().blockChanged(worldPosition);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ConduitBlockEntity host) {
        if (host.initialNetworkScan) {
            host.initialNetworkScan = false;
            host.readLegacyState();
            host.changed();
        }
    }

    @Override public void setRemoved() {
        for (IConduit conduit : conduits.values()) conduit.network = null;
        notifyNetwork();
        super.setRemoved();
    }

    @Override public void clearRemoved() {
        super.clearRemoved();
        initialNetworkScan = true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        readLegacyState();
        var parts = new ListTag();
        for (var conduit : conduits.values()) {
            var entry = new CompoundTag();
            entry.putString("type", conduit.conduitType().toString());
            entry.putString("side", conduit.side.getName());
            entry.putString("mode", conduit.mode.name());
            entry.putString("redstone", conduit.redstone.name());
            entry.putInt("priority", conduit.priority);
            parts.add(entry);
        }
        tag.put("parts", parts);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (var conduit : conduits.values()) conduit.network = null;
        conduits.clear();
        legacyRead = tag.contains("parts", Tag.TAG_LIST);
        if (legacyRead) {
            for (Tag value : tag.getList("parts", Tag.TAG_COMPOUND)) {
                var entry = (CompoundTag) value;
                var id = ResourceLocation.tryParse(entry.getString("type"));
                if (id == null || conduits.containsKey(id)) continue;
                var part = new ConduitPart(this, id);
                var side = Direction.byName(entry.getString("side"));
                if (side != null) part.side = side;
                try { part.mode = WorkMode.valueOf(entry.getString("mode")); } catch (IllegalArgumentException ignored) {}
                try { part.redstone = RedstoneMode.valueOf(entry.getString("redstone")); } catch (IllegalArgumentException ignored) {}
                part.priority = entry.getInt("priority");
                conduits.put(id, part);
            }
        } else readLegacyState();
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
