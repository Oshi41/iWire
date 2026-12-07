package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.conduit.ConnectionMode;

public interface IConnection<T> {
    IConduitNetwork network();

    Level getLevel();

    BlockPos pos();

    Direction direction();

    Integer slot();

    IStorageCap<T> storageCap();

    ConnectionMode mode();

    int priority();

    void recordTransfer(long amount);
}
