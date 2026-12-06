package o41i.uc.api.conduit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.network.IConduitNetwork;

import java.util.List;
import java.util.logging.Level;

public interface IConduit  {
    Direction side = Direction.NORTH;
    WorkMode mode = WorkMode.EXTRACT;
    RedstoneMode redstone = RedstoneMode.IGNORED;
    int priority = 0;

    IConduitNetwork network();
    Level getLevel();
    BlockPos pos();
    ResourceLocation conduitType();

    List<IConduit> getConnectedSides();

    void tick(Level level, BlockPos blockPos, BlockState blockState, BlockEntity blockEntity);
}
