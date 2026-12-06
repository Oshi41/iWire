package o41i.uc.api.conduit.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import o41i.uc.api.capability.IStorageCap;

public interface IConduitKind<T> {
    int color();

    IStorageCap<T> createFrom(Level level, BlockPos pos);
}
