package o41i.uc.api.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public interface IPersistent {
    void write(CompoundTag tag);
    void read(CompoundTag tag);
    boolean isDirty();
}
