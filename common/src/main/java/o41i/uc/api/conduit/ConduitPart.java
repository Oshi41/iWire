package o41i.uc.api.conduit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.blockentity.ConduitBlockEntity;

/** A single logical network node within a multipart block. */
public final class ConduitPart extends IConduit {
    private final ConduitBlockEntity host;
    private final ResourceLocation type;

    public ConduitPart(ConduitBlockEntity host, ResourceLocation type) {
        this.host = host;
        this.type = type;
    }

    @Override public Level getLevel() { return host.getLevel(); }
    @Override public BlockPos pos() { return host.getBlockPos(); }
    @Override public ResourceLocation conduitType() { return type; }
    @Override public boolean canConnect(Direction direction) { return !connectionDisconnected(direction); }
    @Override public void publishTransferRate() {
        host.publishTransferRate(type, transferRatePerSecond());
    }
    public void publishConnectionAvailability(Direction direction, boolean available) {
        host.publishConnectionAvailability(type, direction, available);
    }

    @Override
    public void tick(Level level, BlockPos pos, BlockState state, BlockEntity entity) {
        // Transfer scheduling belongs to the network implementation.
    }
}
