package o41i.uc.api.storage.field;

import o41i.uc.api.storage.IPersistent;

public interface IField<T> extends IPersistent {
    String getName();

    T getValue();
    void setValue(T value);
}
