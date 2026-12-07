package o41i.uc.api.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.Api;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.block.MultipartConduitBlock.Part;
import o41i.uc.api.capability.INetworkLevel;
import o41i.uc.api.conduit.ConduitPart;
import o41i.uc.api.conduit.IConduit;
import o41i.uc.api.conduit.IConduitHost;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConduitBlockEntity extends BlockEntity implements IConduitHost {
    private final Map<ResourceLocation, IConduit> conduits = new HashMap<>();

    public ConduitBlockEntity(BlockPos pos, BlockState state) {
        super(Api.CONDUIT_BLOCK_ENTITY.value(), pos, state);
    }

    /** Presence is persisted by vanilla blockstates; the map holds stable runtime nodes. */
    private void syncParts() {
        BlockState state = getBlockState();
        for (Part part : Part.values()) {
            if (state.hasProperty(part.property) && state.getValue(part.property)) {
                conduits.computeIfAbsent(part.id, id -> new ConduitPart(this, id));
            } else {
                IConduit removed = conduits.remove(part.id);
                if (removed != null) removed.network = null;
            }
        }
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        syncParts();
        notifyNetwork();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        for (IConduit conduit : conduits.values()) conduit.network = null;
        notifyNetwork();
    }

    @Override
    public Collection<IConduit> getConduits() {
        syncParts();
        return List.copyOf(conduits.values());
    }

    public boolean addPart(Part part) {
        return addConduit(new ConduitPart(this, part.id));
    }

    public boolean addConduit(IConduit conduit) {
        Part part = Part.byId(conduit.conduitType());
        if (!(level instanceof ServerLevel) || part == null || isRemoved()) return false;
        BlockState state = level.getBlockState(worldPosition);
        if (!(state.getBlock() instanceof MultipartConduitBlock) || state.getValue(part.property)) return false;
        if (!level.setBlock(worldPosition, state.setValue(part.property, true), Block.UPDATE_ALL)) return false;
        conduits.put(part.id, conduit);
        topologyChanged();
        return true;
    }

    public void removeConduit(ResourceLocation type) {
        Part part = Part.byId(type);
        if (part != null) removePart(part);
    }

    /** Removes membership without spawning drops; the interaction or caller owns drops. */
    public boolean removePart(Part part) {
        if (!(level instanceof ServerLevel) || isRemoved()) return false;
        BlockState state = level.getBlockState(worldPosition);
        if (!(state.getBlock() instanceof MultipartConduitBlock) || !state.getValue(part.property)) return false;
        BlockState next = state.setValue(part.property, false);
        boolean changed = MultipartConduitBlock.mask(next) == 0
                ? level.removeBlock(worldPosition, false)
                : level.setBlock(worldPosition, next, Block.UPDATE_ALL);
        if (!changed) return false;
        IConduit removed = conduits.remove(part.id);
        if (removed != null) removed.network = null;
        if (!isRemoved()) topologyChanged();
        else notifyNetwork();
        return true;
    }

    private void topologyChanged() {
        setChanged();
        notifyNetwork();
    }

    private void notifyNetwork() {
        if (level instanceof ServerLevel serverLevel) {
            ((INetworkLevel) serverLevel).getNetworkManager().blockChanged(worldPosition);
        }
    }
}
