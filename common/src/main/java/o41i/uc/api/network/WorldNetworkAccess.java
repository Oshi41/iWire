package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import o41i.uc.api.Api;
import o41i.uc.api.capability.DebugMachineStorage;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.conduit.*;
import o41i.uc.api.kind.IConduitKind;
import java.util.*;

public final class WorldNetworkAccess implements ConduitNetworkManager.Access {
    @Override public Collection<IConduit> conduitsAt(ServerLevel level,BlockPos pos) {
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return List.of();
        var entity=chunk.getBlockEntity(pos,LevelChunk.EntityCreationType.CHECK);
        return entity instanceof IConduitHost host && !entity.isRemoved()?host.getConduits():List.of();
    }
    @Override public boolean connects(IConduit from,IConduit to,Direction direction) {
        return from.conduitType().equals(to.conduitType()) && from.canConnect(direction) && to.canConnect(direction.getOpposite());
    }
    @Override public void assign(IConduit conduit,ConduitNetwork network) { conduit.network=network; }
    @Override public Collection<IConnection<?>> connections(ConduitNetwork network,IConduit conduit,BlockPos target,Direction targetFace) {
        if (!(conduit.getLevel() instanceof ServerLevel level) || !conduit.canConnect(targetFace.getOpposite())) return List.of();
        var chunk=level.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4);
        if(chunk==null)return List.of();
        if(chunk.getBlockState(target).isAir() || chunk.getBlockEntity(target,LevelChunk.EntityCreationType.CHECK) instanceof IConduitHost)return List.of();
        if(Api.DEBUG_MACHINE!=null && chunk.getBlockState(target).is(Api.DEBUG_MACHINE.value()))
            return slots(conduit,target,targetFace,DebugMachineStorage.INSTANCE,ConnectionMode.NONE);
        if(Api.CONDUIT_TYPES_REGISTRY==null)return List.of();
        var kind=Api.CONDUIT_TYPES_REGISTRY.get(conduit.conduitType());
        return kind==null?List.of():discover(kind,level,conduit,target,targetFace);
    }
    private static <T> Collection<IConnection<?>> discover(IConduitKind<T> kind,ServerLevel level,IConduit conduit,BlockPos target,Direction face) {
        var cap=kind.createFrom(level,target,face); if(cap==null)return List.of();
        var mode=conduit.connectionMode(face.getOpposite());
        if(conduit.redstone!=RedstoneMode.IGNORED) {
            boolean complete=true;
            for(Direction d:Direction.values()) { var p=conduit.pos().relative(d); if(level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)==null){complete=false;break;} }
            if(!complete || level.hasNeighborSignal(conduit.pos())!=(conduit.redstone==RedstoneMode.NORMAL)) mode=ConnectionMode.NONE;
        }
        return slots(conduit,target,face,cap,mode);
    }
    static <T> Collection<IConnection<?>> slots(IConduit conduit,BlockPos pos,Direction face,IStorageCap<T> cap,ConnectionMode mode) {
        var result=new ArrayList<IConnection<?>>(); int count=cap.getSlotsCount();
        for(int i=0;i<count;i++)result.add(new ConduitConnection<>(conduit,pos,face,i,cap,mode));
        return result;
    }
}
