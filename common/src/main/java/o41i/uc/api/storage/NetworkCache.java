package o41i.uc.api.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import o41i.uc.api.storage.field.Field;
import o41i.uc.api.storage.field.IField;
import o41i.uc.api.storage.field.ListField;

import java.util.Collection;
import java.util.List;

public class NetworkCache extends SavedData {
    public static NetworkCache find(Level level, BlockPos pos) {
        // todo implement
        return null;
    }

    public final IField<ChunkPos> chunkPos = new Field<>("chunkPos", ChunkPos.ZERO) {
        @Override
        protected Tag writeValue() {
            return LongTag.valueOf(chunkPos.getValue().toLong());
        }

        @Override
        protected ChunkPos from(Tag data) {
            if (data instanceof NumericTag numericTag) {
                return new ChunkPos(numericTag.getAsLong());
            }

            return ChunkPos.ZERO;
        }
    };
    public final IField<List<ConduitSettings>> nodes = new ListField<>("nodes", List.of()) {
        @Override
        protected Tag writeItem(ConduitSettings item) {
            var result = new CompoundTag();
            item.write(result);
            return result;
        }

        @Override
        protected ConduitSettings readItem(Tag data) {
            if (data instanceof CompoundTag compoundTag) {
                var result = new ConduitSettings();
                result.read(compoundTag);
                return result;
            }

            return null;
        }
    };

    private Collection<IField<?>> getFields() {
        return List.of(chunkPos, nodes);
    }

    @Override
    public CompoundTag save(CompoundTag compoundTag, HolderLookup.Provider provider) {
        this.getFields().forEach(x -> x.write(compoundTag));
        return compoundTag;
    }
}
