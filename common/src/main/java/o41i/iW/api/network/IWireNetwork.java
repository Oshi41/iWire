package o41i.iW.api.network;

import o41i.iW.api.wire.IWire;

import java.util.List;

public interface IWireNetwork {
    // list of wires available in this network
    List<IWire> wires();

    // not wires but other inventories
    List<IConnection<?>> connections();
}
