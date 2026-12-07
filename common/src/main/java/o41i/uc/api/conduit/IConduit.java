package o41i.uc.api.conduit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.capability.UniStack;
import o41i.uc.api.network.IConduitNetwork;

public abstract class IConduit {
    public abstract Level getLevel();
    public abstract BlockPos pos();
    public abstract ResourceLocation conduitType();

    public Direction side = Direction.NORTH;
    public RedstoneMode redstone = RedstoneMode.IGNORED;
    public int priority = 0;
    public IConduitNetwork network = null;
    private final ConnectionMode[] connectionModes = {
            ConnectionMode.IMPORT, ConnectionMode.IMPORT, ConnectionMode.IMPORT,
            ConnectionMode.IMPORT, ConnectionMode.IMPORT, ConnectionMode.IMPORT
    };
    private final boolean[] disconnected = new boolean[Direction.values().length];
    private final boolean[] connectionAvailable = new boolean[Direction.values().length];
    private long transferredThisTick;
    private long transferredOverWindow;
    private long transferRatePerSecond;

    public ConnectionMode connectionMode(Direction direction) {
        return connectionModes[direction.ordinal()];
    }

    public void connectionMode(Direction direction, ConnectionMode mode) {
        connectionModes[direction.ordinal()] = mode;
    }

    public boolean connectionDisconnected(Direction direction) {
        return disconnected[direction.ordinal()];
    }

    public void connectionDisconnected(Direction direction, boolean value) {
        disconnected[direction.ordinal()] = value;
    }

    public boolean connectionAvailable(Direction direction) {
        return connectionAvailable[direction.ordinal()];
    }

    public void connectionAvailable(Direction direction, boolean available) {
        connectionAvailable[direction.ordinal()] = available;
    }

    public long transferRatePerSecond() {
        return transferRatePerSecond;
    }

    public void recordTransfer(long amount) {
        transferredThisTick += amount;
    }

    public void finishTransferTick() {
        transferredOverWindow += transferredThisTick;
        transferredThisTick = 0;
    }

    public void finishTransferWindow() {
        transferRatePerSecond = transferredOverWindow;
        transferredOverWindow = 0;
    }

    public void publishTransferRate() {}

    public abstract boolean canConnect(Direction direction);
    public abstract void tick(Level level, BlockPos blockPos, BlockState blockState, BlockEntity blockEntity);
}
