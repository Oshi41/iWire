package o41i.uc.impl.location;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.location.ILocation;
import o41i.uc.api.location.ISidedLocation;

public final class SidedBlockEntityLocation implements ISidedLocation<BlockEntity> {
    private final Level level;
    private final BlockPos pos;
    private final Direction side;

    public SidedBlockEntityLocation(Level level, BlockPos pos, Direction side) {
        this.level = level;
        this.pos = pos;
        this.side = side;
    }

    @Override
    public Level getLevel() {
        return level;
    }

    @Override
    public BlockPos getPos() {
        return pos;
    }

    @Override
    public BlockEntity getSource() {
        return level == null ? null : level.getBlockEntity(pos);
    }

    @Override
    public Direction side() {
        return side;
    }

    @Override
    public int compareTo(ILocation<BlockEntity> other) {
        int positionComparison = pos.compareTo(other.getPos());
        if (positionComparison != 0 || !(other instanceof ISidedLocation<?> sidedLocation)) {
            return positionComparison;
        }
        return Integer.compare(side.get3DDataValue(), sidedLocation.side().get3DDataValue());
    }
}