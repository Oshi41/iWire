package o41i.uc.api.storage.field;

import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;

public class NumField<T extends Number> extends Field<T> {
    private final T value;

    public NumField(String name, T value) {
        super(name, value);
        this.value = value;
    }

    /**
     * @return
     */
    @Override
    protected Tag writeValue() {
        return DoubleTag.valueOf(getValue().doubleValue());
    }

    /**
     * @param data
     * @return
     */
    @Override
    protected T from(Tag data) {
        if (data instanceof NumericTag numTag) {
            return (T) numTag.getAsNumber();
        }

        return value;
    }
}
