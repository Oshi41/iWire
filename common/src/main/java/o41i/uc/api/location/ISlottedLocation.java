package o41i.uc.api.location;

import o41i.uc.api.location.ILocation;

public interface ISlottedLocation<T> extends ILocation<T> {
    int slot();
}
