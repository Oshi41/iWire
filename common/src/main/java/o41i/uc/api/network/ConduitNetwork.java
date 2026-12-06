package o41i.uc.api.network;

import o41i.uc.api.conduit.IConduit;
import o41i.uc.api.network.IConnection;
import o41i.uc.api.network.IConduitNetwork;
import java.util.*;

/** Server-thread-owned connected component. */
public final class ConduitNetwork implements IConduitNetwork {
    private final UUID id;
    private final List<IConduit> conduits;
    private List<IConnection<?>> connections = List.of();

    ConduitNetwork(UUID id, Collection<IConduit> conduits) {
        this.id = id;
        this.conduits = List.copyOf(conduits);
    }

    public UUID id() { return id; }
    @Override public List<IConduit> conduits() { return conduits; }
    @Override public List<IConnection<?>> connections() { return connections; }
    void connections(Collection<IConnection<?>> value) { connections = List.copyOf(value); }
}
