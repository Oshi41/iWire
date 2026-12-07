package o41i.uc.api.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import o41i.uc.api.capability.IStorageCap;

/** A placeable topology node. External transport adapters are not implemented yet. */
public record ExternalConduitKind(int color) implements IConduitKind<Object> {
    @Override public IStorageCap<Object> createFrom(Level level, BlockPos pos, Direction side) { return null; }
}
