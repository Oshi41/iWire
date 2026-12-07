package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.capability.DebugMachineStorage;
import o41i.uc.api.conduit.ConnectionMode;
import o41i.uc.api.conduit.IConduit;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DebugMachineConnectionTest {
    @Test void everyTypeFaceAndModeHasOneInertEndpoint() {
        String[] types = {"ae2", "chemical", "energy", "essence", "fluids", "heat", "items", "mana", "rs"};
        for (String type : types) {
            checkType(ResourceLocation.fromNamespaceAndPath("universal_conduits", type));
        }
        checkType(ResourceLocation.fromNamespaceAndPath("addon", "custom"));
    }

    private static void checkType(ResourceLocation type) {
        IConduit conduit = new IConduit() {
            @Override public Level getLevel() { return null; }
            @Override public BlockPos pos() { return BlockPos.ZERO; }
            @Override public ResourceLocation conduitType() { return type; }
            @Override public boolean canConnect(Direction direction) { return true; }
            @Override public void tick(Level level, BlockPos pos, BlockState state, BlockEntity entity) {}
        };
        for (Direction face : Direction.values()) {
            BlockPos target = conduit.pos().relative(face.getOpposite());
            for (ConnectionMode mode : ConnectionMode.values()) {
                var endpoints = WorldNetworkAccess.debugConnections(conduit, target, face, mode);
                assertEquals(1, endpoints.size());
                var connection = endpoints.iterator().next();
                assertEquals(target, connection.pos());
                assertEquals(face, connection.direction());
                assertEquals(mode, connection.mode());
                assertEquals(0, connection.slot().intValue());
                assertSame(DebugMachineStorage.INSTANCE, connection.storageCap());
                assertTrue(connection.storageCap().getStack(0).isEmpty());
            }
        }
    }
}
