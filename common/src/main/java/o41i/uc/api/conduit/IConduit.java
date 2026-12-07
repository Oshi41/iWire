package o41i.uc.api.conduit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.network.IConduitNetwork;

public abstract class IConduit {
    public abstract Level getLevel();
    public abstract BlockPos pos();
    public abstract ResourceLocation conduitType();

    public Direction side = Direction.NORTH;
    public WorkMode mode = WorkMode.EXTRACT;
    public RedstoneMode redstone = RedstoneMode.IGNORED;
    public int priority = 0;
    public IConduitNetwork network = null;

    public abstract boolean canConnect(Direction direction);
    public abstract void tick(Level level, BlockPos blockPos, BlockState blockState, BlockEntity blockEntity);
}
