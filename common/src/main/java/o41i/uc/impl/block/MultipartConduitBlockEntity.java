package o41i.uc.impl.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.API;
import o41i.uc.impl.multipart.ConduitParts;
import o41i.uc.platform.Services;

public class MultipartConduitBlockEntity extends BlockEntity {
    private final ConduitParts parts = new ConduitParts();

    public MultipartConduitBlockEntity(BlockPos pos, BlockState state) {
        super(API.BLOCK_ENTITIES.CONDUIT.value(), pos, state);
    }

    public ConduitParts parts() {
        return parts;
    }

    /**
     * Call after every server-side multipart edit to save and sync the render state.
     */
    public void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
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
            refreshConnections();
            changed();
            return true;
        }
        return false;
    }

    /**
     * Recompute links per layer; conduits of different types never join.
     */
    public void refreshConnections() {
        if (level == null || level.isClientSide) return;
        boolean updated = false;
        for (ResourceLocation id : parts.types()) {
            for (Direction side : Direction.values()) {
                BlockEntity other = level.getBlockEntity(worldPosition.relative(side));
                boolean connected = other instanceof MultipartConduitBlockEntity neighbour
                        && neighbour.parts().contains(id);
                updated |= parts.setConnection(id, side, connected);
            }
        }
        if (updated) changed();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        parts.write(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        parts.read(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        parts.write(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
