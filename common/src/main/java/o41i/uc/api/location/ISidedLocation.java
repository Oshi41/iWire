package o41i.uc.api.location;

import net.minecraft.core.Direction;

public interface ISidedLocation<T> extends ILocation<T> {
    Direction side();
}
