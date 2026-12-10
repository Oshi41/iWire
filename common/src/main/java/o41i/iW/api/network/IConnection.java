package o41i.iW.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import o41i.iW.api.capability.IStorageCap;
import o41i.iW.api.wire.ConnectionMode;

public interface IConnection<T> {
    IWireNetwork network();

    Level getLevel();

    BlockPos pos();

    Direction direction();

    Integer slot();

    IStorageCap<T> storageCap();

    ConnectionMode mode();

    int priority();

    void recordTransfer(long amount);
}
