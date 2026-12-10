package o41i.iW.api.capability;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Read-only virtual debug storage capability contract")
class DebugMachineStorageTest {
    private final DebugMachineStorage<Object> storage = DebugMachineStorage.INSTANCE;
    private final UniStack<Object> stack = new UniStack<>("resource", ignored -> 64L, ignored -> false);

    @Test
    @DisplayName("The debug endpoint exposes exactly one virtual slot for inspection")
    void exposesExactlyOneVirtualSlot() { assertEquals(1, storage.getSlotsCount()); }
    @Test
    @DisplayName("Reading the virtual slot always returns an empty resource stack")
    void neverProvidesResources() { assertTrue(storage.getStack(0).isEmpty()); }
    @Test
    @DisplayName("Insertion simulation always reports zero available capacity")
    void refusesSimulatedInsertion() { assertEquals(0L, storage.simulateInsert(0, stack)); }
    @Test
    @DisplayName("Extraction simulation always reports that no resources are available")
    void refusesSimulatedExtraction() { assertEquals(0L, storage.simulateExtract(0, stack)); }
    @Test
    @DisplayName("Actual insertion is rejected and returns an empty remainder")
    void refusesActualInsertion() { assertTrue(storage.insert(0, stack).isEmpty()); }
    @Test
    @DisplayName("Actual extraction is rejected and returns no extracted resources")
    void refusesActualExtraction() { assertTrue(storage.extract(0, stack).isEmpty()); }
    @Test
    @DisplayName("Rejected insertion and extraction leave both the request and virtual storage unchanged")
    void doesNotModifyInput() {
        storage.insert(0, stack);
        storage.extract(0, stack);
        assertEquals(64L, stack.getAmount());
        assertEquals("resource", stack.stack);
        assertTrue(storage.getStack(0).isEmpty());
    }
    @Test
    @DisplayName("Negative and out-of-range slot indexes safely return empty results without mutating state")
    void invalidSlotsAreSafe() {
        for (int slot : new int[]{Integer.MIN_VALUE, -1, 1, Integer.MAX_VALUE}) {
            assertTrue(storage.getStack(slot).isEmpty());
            assertEquals(0L, storage.simulateInsert(slot, stack));
            assertEquals(0L, storage.simulateExtract(slot, stack));
            assertTrue(storage.insert(slot, stack).isEmpty());
            assertTrue(storage.extract(slot, stack).isEmpty());
        }
    }
    @Test
    @DisplayName("Null and empty resource requests are rejected consistently by simulation and mutation operations")
    void nullAndEmptyRequestsAreSafe() {
        for (UniStack<Object> request : java.util.Arrays.<UniStack<Object>>asList(null, UniStack.EMPTY())) {
            assertEquals(0L, storage.simulateInsert(0, request));
            assertEquals(0L, storage.simulateExtract(0, request));
            assertTrue(storage.insert(0, request).isEmpty());
            assertTrue(storage.extract(0, request).isEmpty());
        }
    }
}
