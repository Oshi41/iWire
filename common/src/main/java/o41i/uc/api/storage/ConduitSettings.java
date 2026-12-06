package o41i.uc.api.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.API;
import o41i.uc.api.conduit.ConduitWorkMode;
import o41i.uc.api.conduit.IConduitType;
import o41i.uc.api.conduit.RedstoneBehavior;
import o41i.uc.api.filter.IFilter;
import o41i.uc.api.location.ISidedLocation;
import o41i.uc.api.speed.ISpeedUpgrade;
import o41i.uc.api.storage.field.*;
import o41i.uc.platform.Services;

import java.util.Collection;
import java.util.List;

public class ConduitSettings implements IPersistent {
    public final IField<DyeColor> channel = new EnumField<>("channel", DyeColor.GREEN);
    public final IField<RedstoneBehavior> redstone = new EnumField<>("redstone", RedstoneBehavior.IGNORE);
    public final IField<ConduitWorkMode> workMode = new EnumField<>("workMode", ConduitWorkMode.EXTRACT);
    public final IField<Integer> priority = new NumField<>("priority", 0);
    public final IField<ISidedLocation<BlockEntity>> conduit = new Field<ISidedLocation<BlockEntity>>("conduit", null) {
        @Override
        protected Tag writeValue() {
            var result = new CompoundTag();

            result.put("pos", NbtUtils.writeBlockPos(this.getValue().getPos()));
            result.put("side", StringTag.valueOf(this.getValue().side().getName()));
            result.put("dimension", StringTag.valueOf(this.getValue().getLevel().location().toString()));

            return result;
        }

        @Override
        protected ISidedLocation<BlockEntity> from(Tag data) {
            if (data instanceof CompoundTag compound) {
                var pos = NbtUtils.readBlockPos(compound, "pos").orElse(BlockPos.ZERO);
                var side = Direction.byName(compound.getString("side"));
                var dimension = ResourceLocation.tryParse(compound.getString("dimension"));
                var key = ResourceKey.create(Registries.DIMENSION, dimension);

                return new ISidedLocation<>() {
                    @Override
                    public Direction side() {
                        return side;
                    }

                    @Override
                    public ResourceKey<Level> getLevel() {
                        return key;
                    }

                    @Override
                    public BlockPos getPos() {
                        return pos;
                    }

                    @Override
                    public BlockEntity getSource() {
                        return null;
                    }

                    @Override
                    public boolean equals(Object obj) {
                        if (obj instanceof ISidedLocation) {
                            var other = (ISidedLocation<BlockEntity>) obj;
                            return pos.equals(other.getPos())
                                    && side == other.side()
                                    && key.equals(other.getLevel()) ;
                        }

                        return super.equals(obj);
                    }
                };
            }

            return null;
        }
    };
    public final IField<List<ISpeedUpgrade>> speedUpgrades = new ListField<>("speed", List.of()) {
        private final Registry<ISpeedUpgrade> registry = Services.PLATFORM.getRegistry(API.REGISTRIES.SPEED_UPGRADE_REGISTRY_KEY);

        @Override
        protected Tag writeItem(ISpeedUpgrade item) {
            return StringTag.valueOf(registry.getKey(item).toString());
        }

        @Override
        protected ISpeedUpgrade readItem(Tag data) {
            var parsed = ResourceLocation.parse(data.getAsString());
            return registry.get(parsed);
        }
    };
    public final IField<List<IFilter>> filters = new ListField<>("filters", List.of()) {
        private final Registry<IFilter> registry = Services.PLATFORM.getRegistry(API.REGISTRIES.FILTER_REGISTRY_KEY);

        @Override
        protected Tag writeItem(IFilter item) {
            return StringTag.valueOf(registry.getKey(item).toString());
        }

        @Override
        protected IFilter readItem(Tag data) {
            var parsed = ResourceLocation.parse(data.getAsString());
            return registry.get(parsed);
        }
    };
    public final IField<IConduitType> conduitType = new Field<>("conduitType", API.CONDUIT_TYPES.ITEMS.value()) {
        private final Registry<IConduitType> registry = Services.PLATFORM.getRegistry(API.REGISTRIES.CONDUIT_TYPES_REGISTRY_KEY);

        @Override
        protected Tag writeValue() {
            return StringTag.valueOf(registry.getKey(this.getValue()).toString());
        }

        @Override
        protected IConduitType from(Tag data) {
            var id = ResourceLocation.parse(data.getAsString());
            return registry.get(id);
        }
    };

    private Collection<IField<?>> getFields(){
        return List.of(channel, redstone, workMode, priority, conduit, speedUpgrades, filters, conduitType);
    }

    @Override
    public void write(CompoundTag tag) {
        this.getFields().forEach(field -> field.write(tag));
    }

    @Override
    public void read(CompoundTag tag) {
        this.getFields().forEach(field -> field.read(tag));
    }
    @Override
    public boolean isDirty() {
        return this.getFields().stream().anyMatch(IField::isDirty);
    }
}
