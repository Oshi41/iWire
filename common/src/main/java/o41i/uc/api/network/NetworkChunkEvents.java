package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import o41i.uc.api.capability.INetworkLevel;
import o41i.uc.api.conduit.IConduitHost;
import java.util.List;

/** Loader lifecycle bridge. No world lookup is performed by chunk callbacks. */
public final class NetworkChunkEvents {
    private NetworkChunkEvents() {}
    public static void loaded(ServerLevel level,LevelChunk chunk) {
        var pos=chunk.getPos();
        execute(level,()-> {
            List<BlockPos> conduits=chunk.getBlockEntities().entrySet().stream()
                    .filter(e->e.getValue() instanceof IConduitHost).map(e->e.getKey().immutable()).toList();
            ((INetworkLevel)level).getNetworkManager().chunkLoaded(pos,conduits,new CompoundTag());
        });
    }
    public static void unloaded(ServerLevel level,LevelChunk chunk) {
        var pos=chunk.getPos();
        execute(level,()->((INetworkLevel)level).getNetworkManager().chunkUnloaded(pos));
    }
    private static void execute(ServerLevel level,Runnable event) {
        var server=level.getServer();
        if(server.isSameThread())event.run();else server.execute(event);
    }
}
