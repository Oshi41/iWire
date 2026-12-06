package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import o41i.uc.api.capability.IStorageCap;

import java.util.logging.Level;

public interface IConnection<T> {
    IConduitNetwork network();

    Level getLevel();

    BlockPos pos();

    Direction direction();

    Integer slot();

    IStorageCap<T> storageCap();
}
