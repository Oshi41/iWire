package o41i.iW.api.network;

import o41i.iW.api.wire.IWire;
import java.util.*;
import java.util.function.BiPredicate;

/** Server-thread-owned loaded view of a persistent logical component. */
public final class WireNetwork implements IWireNetwork {
    private final UUID id;
    private List<IWire> wires;
    private List<IConnection<?>> connections=List.of();
    private BiPredicate<IConnection<?>,IConnection<?>> route=(a,b)->true;
    private long moved;
    WireNetwork(UUID id, Collection<IWire> wires) { this.id=id; this.wires=List.copyOf(wires); }
    public UUID id() { return id; }
    @Override public List<IWire> wires() { return wires; }
    @Override public List<IConnection<?>> connections() { return connections; }
    void wires(Collection<IWire> value) { wires=List.copyOf(value); }
    void connections(Collection<IConnection<?>> value) { connections=List.copyOf(value); }
    void route(BiPredicate<IConnection<?>,IConnection<?>> value) { route=Objects.requireNonNull(value); }
    boolean canTransfer(IConnection<?> a,IConnection<?> b) { return route.test(a,b); }
    void recordTransferred(long amount) { moved+=amount; }
    long takeTransferred() { long value=moved; moved=0; return value; }
}
