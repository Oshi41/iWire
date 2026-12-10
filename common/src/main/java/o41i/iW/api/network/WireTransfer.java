package o41i.iW.api.network;

import o41i.iW.api.capability.UniStack;
import o41i.iW.api.Api;
import o41i.iW.api.wire.ConnectionMode;
import o41i.iW.api.kind.IWireKind;
import o41i.iW.Constants;
import java.util.*;

final class WireTransfer {
    private WireTransfer() {}
    static void transfer(WireNetwork network) {
        if(network.wires().isEmpty())return;
        var kind=Api.WIRE_TYPES_REGISTRY.get(network.wires().getFirst().wireType());
        if(kind!=null)transferTyped(network,kind.transferLimitPerTick(),kind);
    }
    static <T> void transferTyped(WireNetwork network,long transferLimit,IWireKind<T> kind) {
        if(transferLimit<=0)return;
        List<IConnection<?>> imports=new ArrayList<>(),exports=new ArrayList<>();
        for(var c:network.connections()) {
            if(c.mode()==ConnectionMode.IMPORT)imports.add(c); else if(c.mode()==ConnectionMode.EXPORT)exports.add(c);
        }
        if(imports.isEmpty()||exports.isEmpty())return;
        exports.sort(Comparator.<IConnection<?>>comparingInt(IConnection::priority).reversed().thenComparing(c->c.pos().asLong()).thenComparingInt(c->c.direction().ordinal()).thenComparingInt(IConnection::slot));
        for(var source:imports) {
            @SuppressWarnings("unchecked") IConnection<T> typed=(IConnection<T>)source;
            transferSlot(network,typed,source.slot(),exports,transferLimit,kind);
        }
    }
    @SuppressWarnings("unchecked")
    private static <T> void transferSlot(WireNetwork network,IConnection<T> source,int slot,List<IConnection<?>> exports,long limit,IWireKind<T> kind) {
        var sc=source.storageCap(); var available=sc.getStack(slot); if(available==null||available.isEmpty())return;
        long remaining=Math.min(available.getAmount(),limit);
        for(var raw:exports) {
            if(remaining<=0)break;
            IConnection<T> dest=(IConnection<T>)raw;
            if(source.pos().equals(dest.pos())||!network.canTransfer(source,dest))continue;
            var dc=dest.storageCap(); int ds=dest.slot(); var current=dc.getStack(ds);
            if(current!=null&&!current.isEmpty()&&!kind.matches(available,current))continue;
            var request=available.withAmount(remaining); long extractable=sc.simulateExtract(slot,request);
            if(extractable<=0)break;
            request=request.withAmount(Math.min(remaining,extractable)); long insertable=dc.simulateInsert(ds,request);
            if(insertable<=0)continue;
            request=request.withAmount(Math.min(request.getAmount(),insertable));
            UniStack<T> extracted=sc.extract(slot,request); if(extracted==null||extracted.isEmpty())break;
            var inserted=dc.insert(ds,extracted); long moved=inserted==null||inserted.isEmpty()?0:Math.min(extracted.getAmount(),inserted.getAmount());
            long rest=extracted.getAmount()-moved;
            if(rest>0) {
                var restored=sc.insert(slot,extracted.withAmount(rest)); long back=restored==null||restored.isEmpty()?0:Math.min(rest,restored.getAmount());
                if(back<rest)Constants.LOG.error("Could not restore {} units after a partial wire transfer from {} to {}",rest-back,source.pos(),dest.pos());
            }
            if(moved>0) { source.recordTransfer(moved);dest.recordTransfer(moved);network.recordTransferred(moved);remaining-=moved; }
            else break;
        }
    }
}
