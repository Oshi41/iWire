package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.conduit.ConnectionMode;
import o41i.uc.api.conduit.IConduit;

public final class ConduitConnection<T> implements IConnection<T> {
    private final IConduit conduit;
    private final BlockPos pos;
    private final Direction direction;
    private final int slot;
    private final IStorageCap<T> storageCap;
    private final ConnectionMode mode;

    public ConduitConnection(IConduit conduit, BlockPos pos, Direction direction, int slot,
                             IStorageCap<T> storageCap, ConnectionMode mode) {
        this.conduit = conduit;
        this.pos = pos.immutable();
        this.direction = direction;
        this.slot = slot;
        this.storageCap = storageCap;
        this.mode = mode;
    }

    @Override public IConduitNetwork network() { return conduit.network; }
    @Override public Level getLevel() { return conduit.getLevel(); }
    @Override public BlockPos pos() { return pos; }
    @Override public Direction direction() { return direction; }
    @Override public Integer slot() { return slot; }
    @Override public IStorageCap<T> storageCap() { return storageCap; }
    @Override public ConnectionMode mode() { return mode; }
    @Override public int priority() { return conduit.priority; }
    @Override public void recordTransfer(long amount) { conduit.recordTransfer(amount); }
}
