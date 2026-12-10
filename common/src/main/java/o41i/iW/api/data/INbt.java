package o41i.iW.api.data;

import net.minecraft.nbt.CompoundTag;

public interface INbt {
    void load(CompoundTag tag);
    void save(CompoundTag tag);
}
