package o41i.uc.api.network;

import o41i.uc.api.conduit.IConduit;

import java.util.List;

public interface IConduitNetwork {
    // list of conduits available in this network
    List<IConduit> conduits();

    // not conduits but other inventories
    List<IConnection<?>> connections();
}
