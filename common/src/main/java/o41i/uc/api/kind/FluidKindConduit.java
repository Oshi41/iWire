package o41i.uc.api.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

public class FluidKindConduit implements IConduitKind<Fluid> {
    @Override
    public int color() {
        return 0x62CFFF;
    }

    @Override
    public IStorageCap<Fluid> createFrom(Level level, BlockPos pos) {
        var state = level.getFluidState(pos);
        if (state.isEmpty()) return null;

        return new IStorageCap<>() {
            @Override
            public int getSlotsCount() {
                return 1;
            }

            @Override
            public UniStack<Fluid> getStack(int slot) {
                return new UniStack<>(
                        state.getType(),
                        _2 -> (long) state.getAmount(),
                        _1 -> state.isEmpty()
                );
            }
        };
    }
}
