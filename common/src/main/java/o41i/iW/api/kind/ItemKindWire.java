package o41i.iW.api.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import o41i.iW.api.capability.IStorageCap;
import o41i.iW.platform.Services;

public class ItemKindWire implements IWireKind<ItemStack> {
    @Override
    public int color() {
        return 0x009B59;
    }


    @Override
    public IStorageCap<ItemStack> createFrom(Level level, BlockPos pos, Direction side) {
        return Services.PLATFORM.getItemCap(level, pos, side);
    }

    @Override public String transferUnit() {
        return "items/s";
    }
}
