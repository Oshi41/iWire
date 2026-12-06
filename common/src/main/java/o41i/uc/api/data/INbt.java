package o41i.uc.api.data;

import net.minecraft.nbt.CompoundTag;

public interface INbt {
    void load(CompoundTag tag);
    void save(CompoundTag tag);
}
