package o41i.iW.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.iW.api.capability.IStorageCap;
import o41i.iW.api.capability.UniStack;
import o41i.iW.api.wire.ConnectionMode;
import o41i.iW.api.wire.IWire;
import o41i.iW.api.kind.IWireKind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Wire transfer routing, limits, and resource conservation")
class WireTransferTest {
    private static final ResourceLocation TYPE = ResourceLocation.withDefaultNamespace("test");

    @Test
    @DisplayName("An import source transfers only up to the per-tick limit")
    void transfersFromImportToExportAndRecordsRate() {
        TestWire sourceWire = new TestWire(BlockPos.ZERO);
        TestWire destinationWire = new TestWire(BlockPos.ZERO.above());
        TestStorage source = new TestStorage("ore", 100, 0);
        TestStorage destination = new TestStorage(null, 0, 100);
        WireNetwork network = network(List.of(sourceWire, destinationWire),
                connection(sourceWire, source, ConnectionMode.IMPORT, 0),
                connection(destinationWire, destination, ConnectionMode.EXPORT, 0));

        WireTransfer.transferTyped(network, 64, new TestKind());

        assertEquals(36, source.amount);
        assertEquals(64, destination.amount);
        finishWindow(sourceWire);
        finishWindow(destinationWire);
        assertEquals(64, sourceWire.transferRatePerSecond());
        assertEquals(64, destinationWire.transferRatePerSecond());
    }

    @Test
    @DisplayName("Rejected destination capacity is restored to the source")
    void restoresUnacceptedResourcesToTheSource() {
        TestWire sourceWire = new TestWire(BlockPos.ZERO);
        TestWire destinationWire = new TestWire(BlockPos.ZERO.above());
        TestStorage source = new TestStorage("ore", 100, 0);
        TestStorage destination = new TestStorage(null, 0, 30);
        WireNetwork network = network(List.of(sourceWire, destinationWire),
                connection(sourceWire, source, ConnectionMode.IMPORT, 0),
                connection(destinationWire, destination, ConnectionMode.EXPORT, 0));

        WireTransfer.transferTyped(network, 64, new TestKind());

        assertEquals(70, source.amount);
        assertEquals(30, destination.amount);
        finishWindow(sourceWire);
        finishWindow(destinationWire);
        assertEquals(30, sourceWire.transferRatePerSecond());
        assertEquals(30, destinationWire.transferRatePerSecond());
    }

    @Test
    @DisplayName("Disabled endpoints do not participate in transfer")
    void noneModeDoesNotParticipateInTransfers() {
        TestWire wire = new TestWire(BlockPos.ZERO);
        TestStorage source = new TestStorage("ore", 100, 0);
        TestStorage destination = new TestStorage(null, 0, 100);
        WireNetwork network = network(List.of(wire),
                connection(wire, source, ConnectionMode.IMPORT, 0),
                connection(wire, destination, ConnectionMode.NONE, 0));

        WireTransfer.transferTyped(network, 64, new TestKind());

        assertEquals(100, source.amount);
        assertEquals(0, destination.amount);
    }

    @Test
    @DisplayName("No source, no destination, or a zero transfer limit produces no mutation")
    void missingEndpointsAndZeroLimitDoNothing() {
        TestWire wire=new TestWire(BlockPos.ZERO);
        TestStorage storage=new TestStorage("ore",20,100);
        WireNetwork onlyImport=network(List.of(wire),
                connection(wire,storage,ConnectionMode.IMPORT,0));
        WireTransfer.transferTyped(onlyImport,64,new TestKind());
        assertEquals(20,storage.amount);

        TestWire exporter=new TestWire(BlockPos.ZERO.above());
        TestStorage destination=new TestStorage(null,0,100);
        WireNetwork onlyExport=network(List.of(exporter),
                connection(exporter,destination,ConnectionMode.EXPORT,0));
        WireTransfer.transferTyped(onlyExport,64,new TestKind());
        assertEquals(0,destination.amount);

        TestWire sourceWire=new TestWire(BlockPos.ZERO);
        TestWire destinationWire=new TestWire(BlockPos.ZERO.above());
        TestStorage source=new TestStorage("ore",20,100);
        TestStorage output=new TestStorage(null,0,100);
        WireNetwork both=network(List.of(sourceWire,destinationWire),
                connection(sourceWire,source,ConnectionMode.IMPORT,0),
                connection(destinationWire,output,ConnectionMode.EXPORT,0));
        WireTransfer.transferTyped(both,0,new TestKind());
        assertEquals(20,source.amount);
        assertEquals(0,output.amount);
    }

    @Test
    @DisplayName("A source cannot feed itself or a destination rejected by network routing")
    void sameEndpointAndRejectedRouteAreSkipped() {
        TestWire sourceWire=new TestWire(BlockPos.ZERO);
        TestWire destinationWire=new TestWire(BlockPos.ZERO.above());
        TestStorage source=new TestStorage("ore",20,100);
        TestStorage output=new TestStorage(null,0,100);
        var sourceConnection=connection(sourceWire,source,ConnectionMode.IMPORT,0);
        var selfConnection=new IConnection<String>() {
            @Override public IWireNetwork network(){return sourceWire.network;}
            @Override public Level getLevel(){return null;}
            @Override public BlockPos pos(){return sourceConnection.pos();}
            @Override public Direction direction(){return Direction.NORTH;}
            @Override public Integer slot(){return 0;}
            @Override public IStorageCap<String> storageCap(){return output;}
            @Override public ConnectionMode mode(){return ConnectionMode.EXPORT;}
            @Override public int priority(){return 0;}
            @Override public void recordTransfer(long amount){}
        };
        WireNetwork samePosition=network(List.of(sourceWire,destinationWire),
                sourceConnection,selfConnection);
        WireTransfer.transferTyped(samePosition,64,new TestKind());
        assertEquals(20,source.amount);
        assertEquals(0,output.amount);

        TestWire anotherSource=new TestWire(BlockPos.ZERO);
        TestWire anotherDestination=new TestWire(BlockPos.ZERO.above());
        TestStorage anotherInput=new TestStorage("ore",20,100);
        TestStorage anotherOutput=new TestStorage(null,0,100);
        WireNetwork denied=network(List.of(anotherSource,anotherDestination),
                connection(anotherSource,anotherInput,ConnectionMode.IMPORT,0),
                connection(anotherDestination,anotherOutput,ConnectionMode.EXPORT,0));
        denied.route((from,to)->false);
        WireTransfer.transferTyped(denied,64,new TestKind());
        assertEquals(20,anotherInput.amount);
        assertEquals(0,anotherOutput.amount);
    }

    @Test
    @DisplayName("A mismatched resource is skipped and a later compatible destination is tried")
    void incompatibleDestinationDoesNotBlockLaterDestination() {
        TestWire sourceWire=new TestWire(BlockPos.ZERO);
        TestWire wrongWire=new TestWire(BlockPos.ZERO.above());
        TestWire rightWire=new TestWire(BlockPos.ZERO.east());
        TestStorage source=new TestStorage("ore",20,100);
        TestStorage wrong=new TestStorage("sand",1,100);
        TestStorage right=new TestStorage(null,0,100);
        var wrongConnection=connection(wrongWire,wrong,ConnectionMode.EXPORT,1);
        var rightConnection=connection(rightWire,right,ConnectionMode.EXPORT,0);
        WireNetwork network=network(List.of(sourceWire,wrongWire,rightWire),
                connection(sourceWire,source,ConnectionMode.IMPORT,0),wrongConnection,rightConnection);

        WireTransfer.transferTyped(network,64,new TestKind());

        assertEquals(1,wrong.amount);
        assertEquals(20,right.amount);
        assertEquals(0,source.amount);
    }

    @Test
    @DisplayName("An endpoint that rejects simulation does not prevent trying the next endpoint")
    void failedInsertSimulationFallsThroughToNextDestination() {
        TestWire sourceWire=new TestWire(BlockPos.ZERO);
        TestWire blockedWire=new TestWire(BlockPos.ZERO.above());
        TestWire readyWire=new TestWire(BlockPos.ZERO.east());
        TestStorage source=new TestStorage("ore",20,100);
        TestStorage blocked=new TestStorage(null,0,0);
        TestStorage ready=new TestStorage(null,0,100);
        WireNetwork network=network(List.of(sourceWire,blockedWire,readyWire),
                connection(sourceWire,source,ConnectionMode.IMPORT,0),
                connection(blockedWire,blocked,ConnectionMode.EXPORT,1),
                connection(readyWire,ready,ConnectionMode.EXPORT,0));

        WireTransfer.transferTyped(network,64,new TestKind());

        assertEquals(0,blocked.amount);
        assertEquals(20,ready.amount);
        assertEquals(0,source.amount);
    }

    @Test
    @DisplayName("Empty sources and non-positive extraction simulations stop safely")
    void emptySourcesAndDeniedExtractionDoNothing() {
        TestWire sourceWire=new TestWire(BlockPos.ZERO);
        TestWire destinationWire=new TestWire(BlockPos.ZERO.above());
        TestStorage emptySource=new TestStorage("ore",0,100);
        TestStorage output=new TestStorage(null,0,100);
        WireNetwork empty=network(List.of(sourceWire,destinationWire),
                connection(sourceWire,emptySource,ConnectionMode.IMPORT,0),
                connection(destinationWire,output,ConnectionMode.EXPORT,0));
        WireTransfer.transferTyped(empty,64,new TestKind());
        assertEquals(0,output.amount);

        TestWire source2=new TestWire(BlockPos.ZERO);
        TestWire destination2=new TestWire(BlockPos.ZERO.above());
        TestStorage deniedSource=new TestStorage("ore",20,100);
        deniedSource.denyExtraction=true;
        TestStorage output2=new TestStorage(null,0,100);
        WireNetwork denied=network(List.of(source2,destination2),
                connection(source2,deniedSource,ConnectionMode.IMPORT,0),
                connection(destination2,output2,ConnectionMode.EXPORT,0));
        WireTransfer.transferTyped(denied,64,new TestKind());
        assertEquals(20,deniedSource.amount);
        assertEquals(0,output2.amount);
    }

    @Test
    @DisplayName("Null or empty extraction results abort without mutating destinations")
    void unsuccessfulExtractionDoesNotInsert() {
        for(boolean returnNull:new boolean[]{true,false}) {
            TestWire sourceWire=new TestWire(BlockPos.ZERO);
            TestWire destinationWire=new TestWire(BlockPos.ZERO.above());
            TestStorage source=new TestStorage("ore",20,100);
            source.nullExtraction=returnNull;
            source.emptyExtraction=!returnNull;
            TestStorage output=new TestStorage(null,0,100);
            WireNetwork network=network(List.of(sourceWire,destinationWire),
                    connection(sourceWire,source,ConnectionMode.IMPORT,0),
                    connection(destinationWire,output,ConnectionMode.EXPORT,0));

            WireTransfer.transferTyped(network,64,new TestKind());

            assertEquals(20,source.amount);
            assertEquals(0,output.amount);
        }
    }

    @Test
    @DisplayName("Partial or null destination results restore unaccepted resources")
    void partialAndNullInsertionsAttemptSourceRestore() {
        for(boolean returnNull:new boolean[]{true,false}) {
            TestWire sourceWire=new TestWire(BlockPos.ZERO);
            TestWire destinationWire=new TestWire(BlockPos.ZERO.above());
            TestStorage source=new TestStorage("ore",20,100);
            TestStorage destination=new TestStorage(null,0,100);
            destination.nullInsertion=returnNull;
            destination.partialInsertion=!returnNull;
            destination.partialAmount=5;
            WireNetwork network=network(List.of(sourceWire,destinationWire),
                    connection(sourceWire,source,ConnectionMode.IMPORT,0),
                    connection(destinationWire,destination,ConnectionMode.EXPORT,0));

            WireTransfer.transferTyped(network,64,new TestKind());

            assertEquals(returnNull?20:15,source.amount);
            assertEquals(returnNull?0:5,destination.amount);
        }
    }

    @Test
    @DisplayName("A failed source rollback is logged without corrupting transfer accounting")
    void failedRollbackDoesNotCountUnacceptedUnitsAsMoved() {
        TestWire sourceWire=new TestWire(BlockPos.ZERO);
        TestWire destinationWire=new TestWire(BlockPos.ZERO.above());
        TestStorage source=new TestStorage("ore",20,100);
        source.rejectInsertion=true;
        TestStorage destination=new TestStorage(null,0,100);
        destination.partialInsertion=true;
        destination.partialAmount=5;
        WireNetwork network=network(List.of(sourceWire,destinationWire),
                connection(sourceWire,source,ConnectionMode.IMPORT,0),
                connection(destinationWire,destination,ConnectionMode.EXPORT,0));

        WireTransfer.transferTyped(network,64,new TestKind());

        assertEquals(0,source.amount);
        assertEquals(5,destination.amount);
        assertEquals(5,network.takeTransferred());
    }

    @Test
    @DisplayName("Network snapshots are immutable and route predicates gate transfer access")
    void networkViewsAreDefensiveAndRoutesAreReplaceable() {
        TestWire wire=new TestWire(BlockPos.ZERO);
        var original=new java.util.ArrayList<IWire>(List.of(wire));
        WireNetwork network=new WireNetwork(UUID.randomUUID(),original);
        original.clear();
        assertEquals(1,network.wires().size());
        assertThrows(UnsupportedOperationException.class,()->network.wires().clear());
        assertTrue(network.canTransfer(null,null));
        network.route((from,to)->false);
        assertFalse(network.canTransfer(null,null));
        network.recordTransferred(12);
        assertEquals(12,network.takeTransferred());
        assertEquals(0,network.takeTransferred());
        assertThrows(NullPointerException.class,()->network.route(null));
    }

    private static void finishWindow(TestWire wire) {
        for (int tick = 0; tick < 20; tick++) wire.finishTransferTick();
        wire.finishTransferWindow();
    }

    private static WireNetwork network(List<TestWire> wires, IConnection<?>... connections) {
        WireNetwork network = new WireNetwork(UUID.randomUUID(),
                wires.stream().map(wire -> (IWire) wire).toList());
        network.connections(List.of(connections));
        wires.forEach(wire -> wire.network = network);
        return network;
    }

    private static IConnection<String> connection(TestWire wire, TestStorage storage,
                                                  ConnectionMode mode, int priority) {
        return new IConnection<>() {
            @Override public IWireNetwork network() { return wire.network; }
            @Override public Level getLevel() { return null; }
            @Override public BlockPos pos() { return storage.pos; }
            @Override public Direction direction() { return Direction.NORTH; }
            @Override public Integer slot() { return 0; }
            @Override public IStorageCap<String> storageCap() { return storage; }
            @Override public ConnectionMode mode() { return mode; }
            @Override public int priority() { return priority; }
            @Override public void recordTransfer(long amount) { wire.recordTransfer(amount); }
        };
    }

    private static final class TestWire extends IWire {
        private final BlockPos position;
        private TestWire(BlockPos position) { this.position = position; side = Direction.NORTH; }
        @Override public Level getLevel() { return null; }
        @Override public BlockPos pos() { return position; }
        @Override public ResourceLocation wireType() { return TYPE; }
        @Override public boolean canConnect(Direction direction) { return true; }
        @Override public void tick(Level level, BlockPos pos, BlockState state, BlockEntity entity) {}
    }

    private static final class TestKind implements IWireKind<String> {
        @Override public int color() { return 0; }
        @Override public IStorageCap<String> createFrom(Level level, BlockPos pos, Direction side) { return null; }
    }

    private static final class TestStorage implements IStorageCap<String> {
        private final BlockPos pos;
        private String resource;
        private long amount;
        private final long capacity;
        private boolean denyExtraction;
        private boolean nullExtraction;
        private boolean emptyExtraction;
        private boolean nullInsertion;
        private boolean partialInsertion;
        private boolean rejectInsertion;
        private long partialAmount;

        private TestStorage(String resource, long amount, long capacity) {
            this.pos = BlockPos.containing(amount, capacity, 0);
            this.resource = resource;
            this.amount = amount;
            this.capacity = capacity;
        }

        @Override public int getSlotsCount() { return 1; }
        @Override public UniStack<String> getStack(int slot) {
            return amount == 0 ? UniStack.EMPTY() : stack(amount);
        }
        @Override public long simulateInsert(int slot, UniStack<String> stack) {
            if (slot != 0 || stack == null || stack.isEmpty()
                    || (amount > 0 && !resource.equals(stack.stack))) return 0;
            return Math.min(stack.getAmount(), capacity - amount);
        }
        @Override public long simulateExtract(int slot, UniStack<String> stack) {
            if (denyExtraction || slot != 0 || stack == null || stack.isEmpty()
                    || amount == 0 || !resource.equals(stack.stack)) return 0;
            return Math.min(amount, stack.getAmount());
        }
        @Override public UniStack<String> insert(int slot, UniStack<String> stack) {
            if(rejectInsertion)return UniStack.EMPTY();
            if(nullInsertion)return null;
            long inserted=partialInsertion?Math.min(partialAmount,simulateInsert(slot,stack)):simulateInsert(slot,stack);
            if(inserted<=0)return UniStack.EMPTY();
            if(resource==null)resource=stack.stack;
            amount+=inserted;
            return stack(inserted);
        }
        @Override public UniStack<String> extract(int slot, UniStack<String> stack) {
            if(nullExtraction)return null;
            if(emptyExtraction)return UniStack.EMPTY();
            long extracted=simulateExtract(slot,stack);
            if(extracted<=0)return UniStack.EMPTY();
            amount-=extracted;
            return stack(extracted);
        }
        private UniStack<String> stack(long size) {
            return new UniStack<>(resource, ignored -> size, ignored -> false);
        }
    }
}
