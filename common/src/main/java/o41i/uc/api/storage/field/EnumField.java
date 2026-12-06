package o41i.uc.api.storage.field;

import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

public class EnumField<T extends Enum<T>> extends Field<T> {
    private final T _defaultValue;
    private final Class<T> enumClass;

    public EnumField(String name, T value) {
        super(name, value);
        this._defaultValue = value;
        this.enumClass = value.getDeclaringClass();
    }

    @Override
    protected Tag writeValue() {
        return StringTag.valueOf(this.getValue().name());
    }

    @Override
    protected T from(Tag data) {
        if (data instanceof StringTag stringTag) {
            try {
                return Enum.valueOf(this.enumClass, stringTag.getAsString());
            } catch (IllegalArgumentException ignored) {
                // Unknown or removed enum constant.
            }
        }

        return this._defaultValue;
    }
}
