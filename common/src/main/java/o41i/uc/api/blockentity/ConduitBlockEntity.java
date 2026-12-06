package o41i.uc.api.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.capability.INetworkLevel;
import o41i.uc.api.conduit.IConduit;
import o41i.uc.api.conduit.IConduitHost;
import o41i.uc.api.registries.BlockEntities;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConduitBlockEntity extends BlockEntity implements IConduitHost {
    private final Map<ResourceLocation, IConduit> conduits = new HashMap<>();

    public ConduitBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.CONDUIT.value(), pos, state);
    }

    @Override
    public Collection<IConduit> getConduits() {
        return List.copyOf(conduits.values());
    }

    public boolean addConduit(IConduit conduit) {
        if (conduits.containsKey(conduit.conduitType())) {
            return false;
        }

        conduits.put(conduit.conduitType(), conduit);
        topologyChanged();
        return true;
    }

    public void removeConduit(ResourceLocation type) {
        IConduit removed = conduits.remove(type);

        if (removed != null) {
            removed.network = null;
            topologyChanged();
        }
    }

    private void topologyChanged() {
        setChanged();

        if (level instanceof ServerLevel serverLevel) {
            ((INetworkLevel) serverLevel)
                    .getNetworkManager()
                    .blockChanged(worldPosition);
        }
    }
}