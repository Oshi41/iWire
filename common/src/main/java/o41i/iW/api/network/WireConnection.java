package o41i.iW.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import o41i.iW.api.capability.IStorageCap;
import o41i.iW.api.wire.ConnectionMode;
import o41i.iW.api.wire.IWire;

public final class WireConnection<T> implements IConnection<T> {
    private final IWire wire;
    private final BlockPos pos;
    private final Direction direction;
    private final int slot;
    private final IStorageCap<T> storageCap;
    private final ConnectionMode mode;

    public WireConnection(IWire wire, BlockPos pos, Direction direction, int slot,
                             IStorageCap<T> storageCap, ConnectionMode mode) {
        this.wire = wire;
        this.pos = pos.immutable();
        this.direction = direction;
        this.slot = slot;
        this.storageCap = storageCap;
        this.mode = mode;
    }

    @Override public IWireNetwork network() { return wire.network; }
    @Override public Level getLevel() { return wire.getLevel(); }
    @Override public BlockPos pos() { return pos; }
    @Override public Direction direction() { return direction; }
    @Override public Integer slot() { return slot; }
    @Override public IStorageCap<T> storageCap() { return storageCap; }
    @Override public ConnectionMode mode() { return mode; }
    @Override public int priority() { return wire.priority; }
    @Override public void recordTransfer(long amount) { wire.recordTransfer(amount); }
}
