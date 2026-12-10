package o41i.iW.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.iW.api.capability.DebugMachineStorage;
import o41i.iW.api.wire.ConnectionMode;
import o41i.iW.api.wire.IWire;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("World-backed connection discovery and endpoint descriptors")
class WorldNetworkAccessTest {
    private static IWire wire(){return new IWire() {
        @Override public Level getLevel(){return null;}
        @Override public BlockPos pos(){return BlockPos.ZERO;}
        @Override public ResourceLocation wireType(){return ResourceLocation.fromNamespaceAndPath("test","wire");}
        @Override public boolean canConnect(Direction d){return true;}
        @Override public void tick(Level l,BlockPos p,BlockState s,BlockEntity e){}
    };}
    @Test
    @DisplayName("Connection discovery returns no endpoints when the wire has no server-level context")
    void refusesLookupWithoutServerLevel(){
        assertTrue(new WorldNetworkAccess().connections(null,wire(),BlockPos.ZERO.above(),Direction.DOWN).isEmpty());
    }
    @Test
    @DisplayName("Discovered slot descriptors retain the target position, face, mode, priority, network, and storage adapter")
    void slotDescriptorPreservesTargetSideModeAndNetwork(){
        var c=wire();var network=new WireNetwork(UUID.randomUUID(),List.of(c));c.network=network;c.priority=7;
        var links=WorldNetworkAccess.slots(c,BlockPos.ZERO.above(),Direction.DOWN,DebugMachineStorage.INSTANCE,ConnectionMode.EXPORT);
        assertEquals(1,links.size());var link=links.iterator().next();
        assertEquals(BlockPos.ZERO.above(),link.pos());assertEquals(Direction.DOWN,link.direction());
        assertEquals(0,link.slot().intValue());assertEquals(ConnectionMode.EXPORT,link.mode());
        assertEquals(7,link.priority());assertSame(network,link.network());assertSame(DebugMachineStorage.INSTANCE,link.storageCap());
    }
}
