package o41i.iW.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import o41i.iW.api.Api;
import o41i.iW.api.capability.DebugMachineStorage;
import o41i.iW.api.capability.IStorageCap;
import o41i.iW.api.wire.*;
import o41i.iW.api.kind.IWireKind;
import java.util.*;

public final class WorldNetworkAccess implements WireNetworkManager.Access {
    @Override public Collection<IWire> wiresAt(ServerLevel level,BlockPos pos) {
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return List.of();
        var entity=chunk.getBlockEntity(pos,LevelChunk.EntityCreationType.CHECK);
        return entity instanceof IWireHost host && !entity.isRemoved()?host.getWires():List.of();
    }
    @Override public boolean connects(IWire from,IWire to,Direction direction) {
        return from.wireType().equals(to.wireType()) && from.canConnect(direction) && to.canConnect(direction.getOpposite());
    }
    @Override public void assign(IWire wire,WireNetwork network) { wire.network=network; }
    @Override public Collection<IConnection<?>> connections(WireNetwork network,IWire wire,BlockPos target,Direction targetFace) {
        if (!(wire.getLevel() instanceof ServerLevel level) || !wire.canConnect(targetFace.getOpposite())) return List.of();
        var chunk=level.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4);
        if(chunk==null)return List.of();
        if(chunk.getBlockState(target).isAir() || chunk.getBlockEntity(target,LevelChunk.EntityCreationType.CHECK) instanceof IWireHost)return List.of();
        if(Api.DEBUG_MACHINE!=null && chunk.getBlockState(target).is(Api.DEBUG_MACHINE.value()))
            return slots(wire,target,targetFace,DebugMachineStorage.INSTANCE,ConnectionMode.NONE);
        if(Api.WIRE_TYPES_REGISTRY==null)return List.of();
        var kind=Api.WIRE_TYPES_REGISTRY.get(wire.wireType());
        return kind==null?List.of():discover(kind,level,wire,target,targetFace);
    }
    private static <T> Collection<IConnection<?>> discover(IWireKind<T> kind,ServerLevel level,IWire wire,BlockPos target,Direction face) {
        var cap=kind.createFrom(level,target,face); if(cap==null)return List.of();
        var mode=wire.connectionMode(face.getOpposite());
        if(wire.redstone!=RedstoneMode.IGNORED) {
            boolean complete=true;
            for(Direction d:Direction.values()) { var p=wire.pos().relative(d); if(level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)==null){complete=false;break;} }
            if(!complete || level.hasNeighborSignal(wire.pos())!=(wire.redstone==RedstoneMode.NORMAL)) mode=ConnectionMode.NONE;
        }
        return slots(wire,target,face,cap,mode);
    }
    static <T> Collection<IConnection<?>> slots(IWire wire,BlockPos pos,Direction face,IStorageCap<T> cap,ConnectionMode mode) {
        var result=new ArrayList<IConnection<?>>(); int count=cap.getSlotsCount();
        for(int i=0;i<count;i++)result.add(new WireConnection<>(wire,pos,face,i,cap,mode));
        return result;
    }
}
