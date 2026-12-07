package o41i.uc.api.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.platform.Services;

public class EnergyKindConduit implements IConduitKind<Long> {
    @Override
    public int color() {
        return 0xFF390F;
    }

    @Override
    public IStorageCap<Long> createFrom(Level level, BlockPos pos, Direction side) {
        return Services.PLATFORM.getEnergyCap(level, pos, side);
    }

    @Override public long transferLimitPerTick() {
        return 1000;
    }

    @Override public String transferUnit() {
        return "FE/s";
    }

    @Override public boolean matches(o41i.uc.api.capability.UniStack<Long> source,
                                     o41i.uc.api.capability.UniStack<Long> destination) {
        return true;
    }
}
