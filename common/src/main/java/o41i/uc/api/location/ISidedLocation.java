package o41i.uc.api.location;

import net.minecraft.core.Direction;
import o41i.uc.api.location.ILocation;

public interface ISidedLocation<T> extends ILocation<T> {
    Direction side();
}
