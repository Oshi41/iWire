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
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConduitTransferTest {
    private static final ResourceLocation TYPE = ResourceLocation.withDefaultNamespace("test");

    @Test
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
            if (slot != 0 || stack == null || stack.isEmpty()
                    || amount == 0 || !resource.equals(stack.stack)) return 0;
            return Math.min(amount, stack.getAmount());
        }
        @Override public UniStack<String> insert(int slot, UniStack<String> stack) {
            long inserted = simulateInsert(slot, stack);
            if (inserted <= 0) return UniStack.EMPTY();
            if (resource == null) resource = stack.stack;
            amount += inserted;
            return stack(inserted);
        }
        @Override public UniStack<String> extract(int slot, UniStack<String> stack) {
            long extracted = simulateExtract(slot, stack);
            if (extracted <= 0) return UniStack.EMPTY();
            amount -= extracted;
            return stack(extracted);
        }
        private UniStack<String> stack(long size) {
            return new UniStack<>(resource, ignored -> size, ignored -> false);
        }
    }
}
