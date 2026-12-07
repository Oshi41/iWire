package o41i.uc.api.capability;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DebugMachineStorageTest {
    private final DebugMachineStorage<Object> storage = DebugMachineStorage.INSTANCE;
    private final UniStack<Object> stack = new UniStack<>("resource", ignored -> 64L, ignored -> false);

    @Test void exposesExactlyOneVirtualSlot() { assertEquals(1, storage.getSlotsCount()); }
    @Test void neverProvidesResources() { assertTrue(storage.getStack(0).isEmpty()); }
    @Test void refusesSimulatedInsertion() { assertEquals(0L, storage.simulateInsert(0, stack)); }
    @Test void refusesSimulatedExtraction() { assertEquals(0L, storage.simulateExtract(0, stack)); }
    @Test void refusesActualInsertion() { assertTrue(storage.insert(0, stack).isEmpty()); }
    @Test void refusesActualExtraction() { assertTrue(storage.extract(0, stack).isEmpty()); }
    @Test void doesNotModifyInput() {
        storage.insert(0, stack);
        storage.extract(0, stack);
        assertEquals(64L, stack.getAmount());
        assertEquals("resource", stack.stack);
        assertTrue(storage.getStack(0).isEmpty());
    }
    @Test void invalidSlotsAreSafe() {
        for (int slot : new int[]{Integer.MIN_VALUE, -1, 1, Integer.MAX_VALUE}) {
            assertTrue(storage.getStack(slot).isEmpty());
            assertEquals(0L, storage.simulateInsert(slot, stack));
            assertEquals(0L, storage.simulateExtract(slot, stack));
            assertTrue(storage.insert(slot, stack).isEmpty());
            assertTrue(storage.extract(slot, stack).isEmpty());
        }
    }
    @Test void nullAndEmptyRequestsAreSafe() {
        for (UniStack<Object> request : java.util.Arrays.<UniStack<Object>>asList(null, UniStack.EMPTY())) {
            assertEquals(0L, storage.simulateInsert(0, request));
            assertEquals(0L, storage.simulateExtract(0, request));
            assertTrue(storage.insert(0, request).isEmpty());
            assertTrue(storage.extract(0, request).isEmpty());
        }
    }
}
