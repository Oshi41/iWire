package o41i.uc.api.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.API;
import o41i.uc.api.storage.ConduitSettings;
import o41i.uc.api.storage.NetworkCache;

import java.util.ArrayList;
import java.util.List;

public class ConduitBlockEntity extends BlockEntity implements BlockEntityTicker<ConduitBlockEntity> {
    private final List<ConduitSettings> connections = new ArrayList<>();
    private final NetworkCache networkCache;

    public ConduitBlockEntity(BlockPos pPos, BlockState pBlockState) {
        super(API.BLOCK_ENTITIES.CONDUIT.value(), pPos, pBlockState);
        this.networkCache = NetworkCache.find(level, pPos);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        var pos = this.getBlockPos();


        if (this.networkCache.nodes.getValue().removeIf(x -> x.conduit.getValue().getPos().equals(pos))) {
            this.networkCache.setDirty(true);
        }
    }

    @Override
    public void tick(Level level, BlockPos blockPos, BlockState blockState, ConduitBlockEntity conduitBlockEntity) {
        if (level instanceof ServerLevel serverLevel) {

        }
    }
}
