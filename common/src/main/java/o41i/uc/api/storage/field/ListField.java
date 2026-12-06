package o41i.uc.api.storage.field;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.List;

public abstract class ListField<T> extends Field<List<T>> {
    protected ListField(String name, List<T> value) {
        super(name, value);
    }

    protected abstract Tag writeItem(T item);
    protected abstract T readItem(Tag data);

    @Override
    protected Tag writeValue() {
        var result = new ListTag();

        for (var item : getValue()) {
            result.add(writeItem(item));
        }

        return result;
    }

    @Override
    protected List<T> from(Tag data) {
        if (data instanceof ListTag tag) {
            this.getValue().clear();

            for (Tag item : tag) {
                var arrayItem = readItem(item);
                if (arrayItem != null) {
                    this.getValue().add(arrayItem);
                }
            }
        }

        return List.of();
    }
}
