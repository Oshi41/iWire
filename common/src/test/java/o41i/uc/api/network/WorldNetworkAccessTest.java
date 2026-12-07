package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.conduit.IConduit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldNetworkAccessTest {
    @Test
    void conduitsDoNotConnectToAdjacentMachines() {
        IConduit conduit = new IConduit() {
            @Override public Level getLevel() { return null; }
            @Override public BlockPos pos() { return BlockPos.ZERO; }
            @Override public ResourceLocation conduitType() {
                return ResourceLocation.fromNamespaceAndPath("test", "conduit");
            }
            @Override public boolean canConnect(Direction direction) { return true; }
            @Override public void tick(Level level, BlockPos pos, BlockState state, BlockEntity entity) {}
        };
        assertTrue(new WorldNetworkAccess().connections(null, conduit, BlockPos.ZERO.above(),
                Direction.DOWN).isEmpty());
    }
}
