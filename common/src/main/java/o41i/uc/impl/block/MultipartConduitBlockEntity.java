package o41i.uc.impl.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.API;
import o41i.uc.api.conduit.ConduitWorkMode;
import o41i.uc.impl.multipart.ConduitParts;
import o41i.uc.impl.network.ConduitNetworkCache;
import o41i.uc.impl.transfer.ConduitTransferHandlers;
import o41i.uc.platform.Services;

import java.util.HashMap;
import java.util.Map;

public class MultipartConduitBlockEntity extends BlockEntity {
    private static final String IO_MODES = "IoModes";
    private static final String TYPE = "Type";
    private static final String MODES = "Modes";
    private static final int TRANSFER_INTERVAL = 8;

    private final ConduitParts parts = new ConduitParts();
    // One byte per face per registered conduit type; default INSERT (ordinal 0).
    private final Map<ResourceLocation, byte[]> ioModes = new HashMap<>();
    private boolean refreshOnNextTick = true;

    public MultipartConduitBlockEntity(BlockPos pos, BlockState state) {
        super(API.BLOCK_ENTITIES.CONDUIT.value(), pos, state);
    }

    public ConduitParts parts() {
        return parts;
    }

    public ConduitWorkMode mode(ResourceLocation type, Direction direction) {
        byte[] stored = ioModes.get(type);
        if (stored == null) return ConduitWorkMode.INSERT;
        int index = stored[direction.get3DDataValue()] & 0xFF;
        ConduitWorkMode[] modes = ConduitWorkMode.values();
        return index < modes.length ? modes[index] : ConduitWorkMode.INSERT;
    }

    public void setMode(ResourceLocation type, Direction direction, ConduitWorkMode mode) {
        if (!parts.contains(type) || mode(type, direction) == mode) return;
        ioModes.computeIfAbsent(type, ignored -> new byte[6])[direction.get3DDataValue()]
                = (byte) mode.ordinal();
        changed();
    }

    public ConduitWorkMode cycleMode(ResourceLocation type, Direction direction) {
        ConduitWorkMode[] modes = ConduitWorkMode.values();
        ConduitWorkMode next = modes[(mode(type, direction).ordinal() + 1) % modes.length];
        setMode(type, direction, next);
        return next;
    }

    /** Invalidate path caches and notify clients after server-side edits. */
    public void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            ConduitNetworkCache.invalidate((ServerLevel) level);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    public boolean add(ResourceLocation id) {
        if (parts.add(id, Services.PLATFORM.getRegistry(API.REGISTRIES.CONDUIT_TYPES_REGISTRY_KEY))) {
            refreshConnections();
            changed();
            return true;
        }
        return false;
    }

    public boolean remove(ResourceLocation id) {
        if (parts.remove(id)) {
            ioModes.remove(id);
            refreshConnections();
            changed();
            return true;
        }
        return false;
    }

    /** Only matching types connect. No unloaded chunks are force-loaded. */
    public void refreshConnections() {
        if (level == null || level.isClientSide) return;
        boolean updated = false;
        for (ResourceLocation id : parts.types()) {
            for (Direction side : Direction.values()) {
                BlockPos otherPos = worldPosition.relative(side);
                BlockEntity other = level.hasChunkAt(otherPos) ? level.getBlockEntity(otherPos) : null;
                boolean connected = other instanceof MultipartConduitBlockEntity neighbour
                        && neighbour.parts().contains(id);
                updated |= parts.setConnection(id, side, connected);
            }
        }
        if (updated) changed();
    }

    /** Called from the block's vanilla block-entity ticker (server only). */
    public void serverTick(ServerLevel serverLevel) {
        if (refreshOnNextTick) {
            refreshOnNextTick = false;
            refreshConnections();
        }

        // Spread the work over 8 ticks rather than processing every conduit
        // in a dimension on the same game tick.
        if (Math.floorMod(serverLevel.getGameTime() + worldPosition.hashCode(),
                TRANSFER_INTERVAL) != 0) return;

        for (ResourceLocation type : parts.types()) {
            ConduitTransferHandlers.tick(serverLevel, this, type);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkCache.invalidate(serverLevel);
        }
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        parts.write(tag);
        saveModes(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        parts.read(tag);
        loadModes(tag);
        refreshOnNextTick = true;
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkCache.invalidate(serverLevel);
        }
    }

    private void saveModes(CompoundTag tag) {
        ListTag list = new ListTag();
        for (var entry : ioModes.entrySet()) {
            if (!parts.contains(entry.getKey())) continue;
            CompoundTag io = new CompoundTag();
            io.putString(TYPE, entry.getKey().toString());
            io.putByteArray(MODES, entry.getValue());
            list.add(io);
        }
        tag.put(IO_MODES, list);
    }

    private void loadModes(CompoundTag tag) {
        ioModes.clear();
        ListTag list = tag.getList(IO_MODES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(entry.getString(TYPE));
            byte[] modes = entry.getByteArray(MODES);
            if (id != null && parts.contains(id) && modes.length == 6) {
                ioModes.put(id, modes);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        parts.write(tag);
        saveModes(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
