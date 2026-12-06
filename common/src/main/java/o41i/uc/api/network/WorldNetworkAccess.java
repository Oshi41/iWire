package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import o41i.uc.api.conduit.IConduit;
import o41i.uc.api.conduit.IConduitHost;
import o41i.uc.api.conduit.WorkMode;
import o41i.uc.platform.Services;

import java.util.*;
import java.util.Collection;

public final class WorldNetworkAccess implements ConduitNetworkManager.Access {

    @Override
    public Collection<IConduit> conduitsAt(
            ServerLevel level,
            BlockPos pos
    ) {
        var chunk = level.getChunkSource().getChunkNow(
                pos.getX() >> 4,
                pos.getZ() >> 4
        );

        if (chunk == null) {
            return List.of();
        }

        var entity = chunk.getBlockEntity(
                pos,
                LevelChunk.EntityCreationType.CHECK
        );

        if (entity instanceof IConduitHost host) {
            return host.getConduits();
        }

        return List.of();
    }

    @Override
    public boolean connects(
            IConduit from,
            IConduit to,
            Direction direction
    ) {
        return from.conduitType().equals(to.conduitType())
                && from.canConnect(direction)
                && to.canConnect(direction.getOpposite());
    }

    @Override
    public void assign(
            IConduit conduit,
            ConduitNetwork network
    ) {
        conduit.network = network;
    }

    @Override
    public Collection<IConnection<?>> connections(
            ConduitNetwork network,
            IConduit conduit,
            BlockPos target,
            Direction targetFace
    ) {
        if (!conduit.canConnect(targetFace.getOpposite())) {
            return List.of();
        }

        // todo implement
//        return Services.PLATFORM.findConnections(
//                network,
//                conduit,
//                target,
//                targetFace
//        );
        return List.of();
    }
}