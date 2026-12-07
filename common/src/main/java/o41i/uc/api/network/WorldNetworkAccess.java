package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import o41i.uc.api.block.DebugUniversalMachineBlock;
import o41i.uc.api.capability.DebugMachineStorage;
import o41i.uc.api.conduit.IConduit;
import o41i.uc.api.conduit.IConduitHost;
import o41i.uc.api.conduit.ConnectionMode;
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
        Direction conduitFace = targetFace.getOpposite();
        if (!conduit.canConnect(conduitFace)) {
            return List.of();
        }

        ConnectionMode mode = conduit.connectionMode(conduitFace);
        var kind = o41i.uc.api.Api.CONDUIT_TYPES_REGISTRY.get(conduit.conduitType());
        if (kind == null) return List.of();
        // A debug target is recognized before any loader-specific capability query.
        // The network manager already synchronizes availability from this list, even
        // in NONE mode, so all six sides and every registered kind use the real renderer.
        var level = conduit.getLevel();
        if (level != null && level.hasChunkAt(target)
                && level.getBlockState(target).getBlock() instanceof DebugUniversalMachineBlock) {
            return debugConnections(conduit, target, targetFace, mode);
        }
        return createConnections(kind, conduit, target, targetFace, mode);
    }

    static Collection<IConnection<?>> debugConnections(IConduit conduit, BlockPos target,
                                                       Direction targetFace, ConnectionMode mode) {
        return List.of(new ConduitConnection<>(conduit, target, targetFace, 0,
                DebugMachineStorage.INSTANCE, mode));
    }

    private static <T> Collection<IConnection<?>> createConnections(
            o41i.uc.api.kind.IConduitKind<T> kind, IConduit conduit, BlockPos target,
            Direction targetFace, ConnectionMode mode) {
        var storage = kind.createFrom(conduit.getLevel(), target, targetFace);
        if (storage == null) return List.of();
        var connections = new ArrayList<IConnection<?>>();
        for (int slot = 0; slot < storage.getSlotsCount(); slot++) {
            connections.add(new ConduitConnection<>(conduit, target, targetFace, slot, storage, mode));
        }
        return connections;
    }
}
