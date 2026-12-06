package o41i.uc.api.conduit.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import o41i.uc.api.capability.IStorageCap;

public class EnergyKindConduit implements IConduitKind<Long>{
    @Override
    public int color() {
        return 0xFF390F;
    }
    @Override
    public IStorageCap<Long> createFrom(Level level, BlockPos pos) {
        return null;
    }
}
