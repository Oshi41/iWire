package o41i.uc.api.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.platform.Services;

public class FluidKindConduit implements IConduitKind<Fluid> {
    @Override
    public int color() {
        return 0x62CFFF;
    }

    @Override
    public IStorageCap<Fluid> createFrom(Level level, BlockPos pos, Direction side) {
        return Services.PLATFORM.getFluidCap(level, pos, side);
    }

    @Override public long transferLimitPerTick() {
        return Services.PLATFORM.platform().equals("Fabric") ? 81_000 : 1000;
    }

    @Override public String transferUnit() {
        return "fluid units/s";
    }
}
