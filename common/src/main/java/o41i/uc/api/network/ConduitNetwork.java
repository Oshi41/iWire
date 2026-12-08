package o41i.uc.api.network;

import o41i.uc.api.conduit.IConduit;
import java.util.*;
import java.util.function.BiPredicate;

/** Server-thread-owned loaded view of a persistent logical component. */
public final class ConduitNetwork implements IConduitNetwork {
    private final UUID id;
    private List<IConduit> conduits;
    private List<IConnection<?>> connections=List.of();
    private BiPredicate<IConnection<?>,IConnection<?>> route=(a,b)->true;
    private long moved;
    ConduitNetwork(UUID id, Collection<IConduit> conduits) { this.id=id; this.conduits=List.copyOf(conduits); }
    public UUID id() { return id; }
    @Override public List<IConduit> conduits() { return conduits; }
    @Override public List<IConnection<?>> connections() { return connections; }
    void conduits(Collection<IConduit> value) { conduits=List.copyOf(value); }
    void connections(Collection<IConnection<?>> value) { connections=List.copyOf(value); }
    void route(BiPredicate<IConnection<?>,IConnection<?>> value) { route=Objects.requireNonNull(value); }
    boolean canTransfer(IConnection<?> a,IConnection<?> b) { return route.test(a,b); }
    void recordTransferred(long amount) { moved+=amount; }
    long takeTransferred() { long value=moved; moved=0; return value; }
}
