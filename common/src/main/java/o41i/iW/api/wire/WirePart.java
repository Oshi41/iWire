package o41i.iW.api.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.iW.api.blockentity.WireBlockEntity;

/** A single logical network node within a multipart block. */
public final class WirePart extends IWire {
    private final WireBlockEntity host;
    private final ResourceLocation type;

    public WirePart(WireBlockEntity host, ResourceLocation type) {
        this.host = host;
        this.type = type;
    }

    @Override public Level getLevel() { return host.getLevel(); }
    @Override public BlockPos pos() { return host.getBlockPos(); }
    @Override public ResourceLocation wireType() { return type; }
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
