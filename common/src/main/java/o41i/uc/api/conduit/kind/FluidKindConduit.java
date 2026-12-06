package o41i.uc.api.conduit.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import o41i.uc.api.capability.IStorageCap;

public class FluidKindConduit implements IConduitKind<FluidState> {
    @Override
    public int color() {
        return 0x62CFFF;
    }

    @Override
    public IStorageCap<FluidState> createFrom(Level level, BlockPos pos) {
        // todo implement, platform agnostic
        return null;
    }
}
