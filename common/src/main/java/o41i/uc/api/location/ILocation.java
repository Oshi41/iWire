package o41i.uc.api.location;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public interface ILocation<T> {
    Level getLevel();
    BlockPos getPos();

    // can be Entity or BlockEntity
    T getSource();
}
