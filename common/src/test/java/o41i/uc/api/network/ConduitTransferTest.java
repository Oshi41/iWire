package o41i.uc.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;
import o41i.uc.api.conduit.ConnectionMode;
import o41i.uc.api.conduit.IConduit;
import o41i.uc.api.kind.IConduitKind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Conduit transfer routing, limits, and resource conservation")
class ConduitTransferTest {
    private static final ResourceLocation TYPE = ResourceLocation.withDefaultNamespace("test");

    @Test
    @DisplayName("An import source transfers only up to the per-tick limit")
    void transfersFromImportToExportAndRecordsRate() {
        TestConduit sourceConduit = new TestConduit(BlockPos.ZERO);
        TestConduit destinationConduit = new TestConduit(BlockPos.ZERO.above());
        TestStorage source = new TestStorage("ore", 100, 0);
        TestStorage destination = new TestStorage(null, 0, 100);
        ConduitNetwork network = network(List.of(sourceConduit, destinationConduit),
                connection(sourceConduit, source, ConnectionMode.IMPORT, 0),
                connection(destinationConduit, destination, ConnectionMode.EXPORT, 0));

        ConduitTransfer.transferTyped(network, 64, new TestKind());

        assertEquals(36, source.amount);
        assertEquals(64, destination.amount);
        finishWindow(sourceConduit);
        finishWindow(destinationConduit);
        assertEquals(64, sourceConduit.transferRatePerSecond());
        assertEquals(64, destinationConduit.transferRatePerSecond());
    }

    @Test
    @DisplayName("Rejected destination capacity is restored to the source")
    void restoresUnacceptedResourcesToTheSource() {
        TestConduit sourceConduit = new TestConduit(BlockPos.ZERO);
        TestConduit destinationConduit = new TestConduit(BlockPos.ZERO.above());
        TestStorage source = new TestStorage("ore", 100, 0);
        TestStorage destination = new TestStorage(null, 0, 30);
        ConduitNetwork network = network(List.of(sourceConduit, destinationConduit),
                connection(sourceConduit, source, ConnectionMode.IMPORT, 0),
                connection(destinationConduit, destination, ConnectionMode.EXPORT, 0));

        ConduitTransfer.transferTyped(network, 64, new TestKind());

        assertEquals(70, source.amount);
        assertEquals(30, destination.amount);
        finishWindow(sourceConduit);
        finishWindow(destinationConduit);
        assertEquals(30, sourceConduit.transferRatePerSecond());
        assertEquals(30, destinationConduit.transferRatePerSecond());
    }

    @Test
    @DisplayName("Disabled endpoints do not participate in transfer")
    void noneModeDoesNotParticipateInTransfers() {
        TestConduit conduit = new TestConduit(BlockPos.ZERO);
        TestStorage source = new TestStorage("ore", 100, 0);
        TestStorage destination = new TestStorage(null, 0, 100);
        ConduitNetwork network = network(List.of(conduit),
                connection(conduit, source, ConnectionMode.IMPORT, 0),
                connection(conduit, destination, ConnectionMode.NONE, 0));

        ConduitTransfer.transferTyped(network, 64, new TestKind());

        assertEquals(100, source.amount);
        assertEquals(0, destination.amount);
    }

    @Test
    @DisplayName("No source, no destination, or a zero transfer limit produces no mutation")
    void missingEndpointsAndZeroLimitDoNothing() {
        TestConduit conduit=new TestConduit(BlockPos.ZERO);
        TestStorage storage=new TestStorage("ore",20,100);
        ConduitNetwork onlyImport=network(List.of(conduit),
                connection(conduit,storage,ConnectionMode.IMPORT,0));
        ConduitTransfer.transferTyped(onlyImport,64,new TestKind());
        assertEquals(20,storage.amount);

        TestConduit exporter=new TestConduit(BlockPos.ZERO.above());
        TestStorage destination=new TestStorage(null,0,100);
        ConduitNetwork onlyExport=network(List.of(exporter),
                connection(exporter,destination,ConnectionMode.EXPORT,0));
        ConduitTransfer.transferTyped(onlyExport,64,new TestKind());
        assertEquals(0,destination.amount);

        TestConduit sourceConduit=new TestConduit(BlockPos.ZERO);
        TestConduit destinationConduit=new TestConduit(BlockPos.ZERO.above());
        TestStorage source=new TestStorage("ore",20,100);
        TestStorage output=new TestStorage(null,0,100);
        ConduitNetwork both=network(List.of(sourceConduit,destinationConduit),
                connection(sourceConduit,source,ConnectionMode.IMPORT,0),
                connection(destinationConduit,output,ConnectionMode.EXPORT,0));
        ConduitTransfer.transferTyped(both,0,new TestKind());
        assertEquals(20,source.amount);
        assertEquals(0,output.amount);
    }

    @Test
    @DisplayName("A source cannot feed itself or a destination rejected by network routing")
    void sameEndpointAndRejectedRouteAreSkipped() {
        TestConduit sourceConduit=new TestConduit(BlockPos.ZERO);
        TestConduit destinationConduit=new TestConduit(BlockPos.ZERO.above());
        TestStorage source=new TestStorage("ore",20,100);
        TestStorage output=new TestStorage(null,0,100);
        var sourceConnection=connection(sourceConduit,source,ConnectionMode.IMPORT,0);
        var selfConnection=new IConnection<String>() {
            @Override public IConduitNetwork network(){return sourceConduit.network;}
            @Override public Level getLevel(){return null;}
            @Override public BlockPos pos(){return sourceConnection.pos();}
            @Override public Direction direction(){return Direction.NORTH;}
            @Override public Integer slot(){return 0;}
            @Override public IStorageCap<String> storageCap(){return output;}
            @Override public ConnectionMode mode(){return ConnectionMode.EXPORT;}
            @Override public int priority(){return 0;}
            @Override public void recordTransfer(long amount){}
        };
        ConduitNetwork samePosition=network(List.of(sourceConduit,destinationConduit),
                sourceConnection,selfConnection);
        ConduitTransfer.transferTyped(samePosition,64,new TestKind());
        assertEquals(20,source.amount);
        assertEquals(0,output.amount);

        TestConduit anotherSource=new TestConduit(BlockPos.ZERO);
        TestConduit anotherDestination=new TestConduit(BlockPos.ZERO.above());
        TestStorage anotherInput=new TestStorage("ore",20,100);
        TestStorage anotherOutput=new TestStorage(null,0,100);
        ConduitNetwork denied=network(List.of(anotherSource,anotherDestination),
                connection(anotherSource,anotherInput,ConnectionMode.IMPORT,0),
                connection(anotherDestination,anotherOutput,ConnectionMode.EXPORT,0));
        denied.route((from,to)->false);
        ConduitTransfer.transferTyped(denied,64,new TestKind());
        assertEquals(20,anotherInput.amount);
        assertEquals(0,anotherOutput.amount);
    }

    @Test
    @DisplayName("A mismatched resource is skipped and a later compatible destination is tried")
    void incompatibleDestinationDoesNotBlockLaterDestination() {
        TestConduit sourceConduit=new TestConduit(BlockPos.ZERO);
        TestConduit wrongConduit=new TestConduit(BlockPos.ZERO.above());
        TestConduit rightConduit=new TestConduit(BlockPos.ZERO.east());
        TestStorage source=new TestStorage("ore",20,100);
        TestStorage wrong=new TestStorage("sand",1,100);
        TestStorage right=new TestStorage(null,0,100);
        var wrongConnection=connection(wrongConduit,wrong,ConnectionMode.EXPORT,1);
        var rightConnection=connection(rightConduit,right,ConnectionMode.EXPORT,0);
        ConduitNetwork network=network(List.of(sourceConduit,wrongConduit,rightConduit),
                connection(sourceConduit,source,ConnectionMode.IMPORT,0),wrongConnection,rightConnection);

        ConduitTransfer.transferTyped(network,64,new TestKind());

        assertEquals(1,wrong.amount);
        assertEquals(20,right.amount);
        assertEquals(0,source.amount);
    }

    @Test
    @DisplayName("An endpoint that rejects simulation does not prevent trying the next endpoint")
    void failedInsertSimulationFallsThroughToNextDestination() {
        TestConduit sourceConduit=new TestConduit(BlockPos.ZERO);
        TestConduit blockedConduit=new TestConduit(BlockPos.ZERO.above());
        TestConduit readyConduit=new TestConduit(BlockPos.ZERO.east());
        TestStorage source=new TestStorage("ore",20,100);
        TestStorage blocked=new TestStorage(null,0,0);
        TestStorage ready=new TestStorage(null,0,100);
        ConduitNetwork network=network(List.of(sourceConduit,blockedConduit,readyConduit),
                connection(sourceConduit,source,ConnectionMode.IMPORT,0),
                connection(blockedConduit,blocked,ConnectionMode.EXPORT,1),
                connection(readyConduit,ready,ConnectionMode.EXPORT,0));

        ConduitTransfer.transferTyped(network,64,new TestKind());

        assertEquals(0,blocked.amount);
        assertEquals(20,ready.amount);
        assertEquals(0,source.amount);
    }

    @Test
    @DisplayName("Empty sources and non-positive extraction simulations stop safely")
    void emptySourcesAndDeniedExtractionDoNothing() {
        TestConduit sourceConduit=new TestConduit(BlockPos.ZERO);
        TestConduit destinationConduit=new TestConduit(BlockPos.ZERO.above());
        TestStorage emptySource=new TestStorage("ore",0,100);
        TestStorage output=new TestStorage(null,0,100);
        ConduitNetwork empty=network(List.of(sourceConduit,destinationConduit),
                connection(sourceConduit,emptySource,ConnectionMode.IMPORT,0),
                connection(destinationConduit,output,ConnectionMode.EXPORT,0));
        ConduitTransfer.transferTyped(empty,64,new TestKind());
        assertEquals(0,output.amount);

        TestConduit source2=new TestConduit(BlockPos.ZERO);
        TestConduit destination2=new TestConduit(BlockPos.ZERO.above());
        TestStorage deniedSource=new TestStorage("ore",20,100);
        deniedSource.denyExtraction=true;
        TestStorage output2=new TestStorage(null,0,100);
        ConduitNetwork denied=network(List.of(source2,destination2),
                connection(source2,deniedSource,ConnectionMode.IMPORT,0),
                connection(destination2,output2,ConnectionMode.EXPORT,0));
        ConduitTransfer.transferTyped(denied,64,new TestKind());
        assertEquals(20,deniedSource.amount);
        assertEquals(0,output2.amount);
    }

    @Test
    @DisplayName("Null or empty extraction results abort without mutating destinations")
    void unsuccessfulExtractionDoesNotInsert() {
        for(boolean returnNull:new boolean[]{true,false}) {
            TestConduit sourceConduit=new TestConduit(BlockPos.ZERO);
            TestConduit destinationConduit=new TestConduit(BlockPos.ZERO.above());
            TestStorage source=new TestStorage("ore",20,100);
            source.nullExtraction=returnNull;
            source.emptyExtraction=!returnNull;
            TestStorage output=new TestStorage(null,0,100);
            ConduitNetwork network=network(List.of(sourceConduit,destinationConduit),
                    connection(sourceConduit,source,ConnectionMode.IMPORT,0),
                    connection(destinationConduit,output,ConnectionMode.EXPORT,0));

            ConduitTransfer.transferTyped(network,64,new TestKind());

            assertEquals(20,source.amount);
            assertEquals(0,output.amount);
        }
    }

    @Test
    @DisplayName("Partial or null destination results restore unaccepted resources")
    void partialAndNullInsertionsAttemptSourceRestore() {
        for(boolean returnNull:new boolean[]{true,false}) {
            TestConduit sourceConduit=new TestConduit(BlockPos.ZERO);
            TestConduit destinationConduit=new TestConduit(BlockPos.ZERO.above());
            TestStorage source=new TestStorage("ore",20,100);
            TestStorage destination=new TestStorage(null,0,100);
            destination.nullInsertion=returnNull;
            destination.partialInsertion=!returnNull;
            destination.partialAmount=5;
            ConduitNetwork network=network(List.of(sourceConduit,destinationConduit),
                    connection(sourceConduit,source,ConnectionMode.IMPORT,0),
                    connection(destinationConduit,destination,ConnectionMode.EXPORT,0));

            ConduitTransfer.transferTyped(network,64,new TestKind());

            assertEquals(returnNull?20:15,source.amount);
            assertEquals(returnNull?0:5,destination.amount);
        }
    }

    @Test
    @DisplayName("A failed source rollback is logged without corrupting transfer accounting")
    void failedRollbackDoesNotCountUnacceptedUnitsAsMoved() {
        TestConduit sourceConduit=new TestConduit(BlockPos.ZERO);
        TestConduit destinationConduit=new TestConduit(BlockPos.ZERO.above());
        TestStorage source=new TestStorage("ore",20,100);
        source.rejectInsertion=true;
        TestStorage destination=new TestStorage(null,0,100);
        destination.partialInsertion=true;
        destination.partialAmount=5;
        ConduitNetwork network=network(List.of(sourceConduit,destinationConduit),
                connection(sourceConduit,source,ConnectionMode.IMPORT,0),
                connection(destinationConduit,destination,ConnectionMode.EXPORT,0));

        ConduitTransfer.transferTyped(network,64,new TestKind());

        assertEquals(0,source.amount);
        assertEquals(5,destination.amount);
        assertEquals(5,network.takeTransferred());
    }

    @Test
    @DisplayName("Network snapshots are immutable and route predicates gate transfer access")
    void networkViewsAreDefensiveAndRoutesAreReplaceable() {
        TestConduit conduit=new TestConduit(BlockPos.ZERO);
        var original=new java.util.ArrayList<IConduit>(List.of(conduit));
        ConduitNetwork network=new ConduitNetwork(UUID.randomUUID(),original);
        original.clear();
        assertEquals(1,network.conduits().size());
        assertThrows(UnsupportedOperationException.class,()->network.conduits().clear());
        assertTrue(network.canTransfer(null,null));
        network.route((from,to)->false);
        assertFalse(network.canTransfer(null,null));
        network.recordTransferred(12);
        assertEquals(12,network.takeTransferred());
        assertEquals(0,network.takeTransferred());
        assertThrows(NullPointerException.class,()->network.route(null));
    }

    private static void finishWindow(TestConduit conduit) {
        for (int tick = 0; tick < 20; tick++) conduit.finishTransferTick();
        conduit.finishTransferWindow();
    }

    private static ConduitNetwork network(List<TestConduit> conduits, IConnection<?>... connections) {
        ConduitNetwork network = new ConduitNetwork(UUID.randomUUID(),
                conduits.stream().map(conduit -> (IConduit) conduit).toList());
        network.connections(List.of(connections));
        conduits.forEach(conduit -> conduit.network = network);
        return network;
    }

    private static IConnection<String> connection(TestConduit conduit, TestStorage storage,
                                                  ConnectionMode mode, int priority) {
        return new IConnection<>() {
            @Override public IConduitNetwork network() { return conduit.network; }
            @Override public Level getLevel() { return null; }
            @Override public BlockPos pos() { return storage.pos; }
            @Override public Direction direction() { return Direction.NORTH; }
            @Override public Integer slot() { return 0; }
            @Override public IStorageCap<String> storageCap() { return storage; }
            @Override public ConnectionMode mode() { return mode; }
            @Override public int priority() { return priority; }
            @Override public void recordTransfer(long amount) { conduit.recordTransfer(amount); }
        };
    }

    private static final class TestConduit extends IConduit {
        private final BlockPos position;
        private TestConduit(BlockPos position) { this.position = position; side = Direction.NORTH; }
        @Override public Level getLevel() { return null; }
        @Override public BlockPos pos() { return position; }
        @Override public ResourceLocation conduitType() { return TYPE; }
        @Override public boolean canConnect(Direction direction) { return true; }
        @Override public void tick(Level level, BlockPos pos, BlockState state, BlockEntity entity) {}
    }

    private static final class TestKind implements IConduitKind<String> {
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
