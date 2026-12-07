package o41i.uc.api.kind;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

public interface IConduitKind<T> {
    int color();

    IStorageCap<T> createFrom(Level level, BlockPos pos, Direction side);

    default long transferLimitPerTick() {
        return 64;
    }

    default String transferUnit() {
        return "units/s";
    }

    default boolean matches(UniStack<T> source, UniStack<T> destination) {
        if (source.stack instanceof ItemStack sourceItem
                && destination.stack instanceof ItemStack destinationItem) {
            return ItemStack.isSameItemSameComponents(sourceItem, destinationItem);
        }
        return java.util.Objects.equals(source.stack, destination.stack);
    }
}
