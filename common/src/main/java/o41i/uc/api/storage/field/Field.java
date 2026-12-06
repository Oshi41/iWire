package o41i.uc.api.storage.field;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public abstract class Field<T> implements IField<T> {
    private final String name;
    private T _prev;
    private T _current;

    protected Field(String name, T value) {
        this.name = name;
        this._current = this._prev = value;
    }

    @Override
    public String getName() {
        return this.name;
    }

    @Override
    public T getValue() {
        return _current;
    }
    @Override
    public void setValue(T value) {
        if (this._current != value) {
            this._current = value;
        }
    }

    protected abstract Tag writeValue();
    protected abstract T from(Tag data);

    @Override
    public void write(CompoundTag tag) {
        tag.put(this.getName(), this.writeValue());
    }

    @Override
    public void read(CompoundTag tag) {
        if (tag == null) return;

        var data = tag.get(this.getName());
        if (data == null) return;


        this.setValue(this.from(data));
        this._prev = this._current;
    }

    @Override
    public boolean isDirty() {
        return this._prev != this._current;
    }
}
