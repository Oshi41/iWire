package o41i.uc.api.location;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.apache.commons.io.function.IOComparator;

public interface ILocation<T> extends Comparable<ILocation<T>> {
    Level getLevel();
    BlockPos getPos();

    // can be Entity or BlockEntity
    T getSource();
}
