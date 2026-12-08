package o41i.uc.api.capability;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("UniStack resource and amount contract")
class UniStackTest {
    @Test
    @DisplayName("The shared empty stack is empty and reports zero amount")
    void sharedEmptyStackIsEmpty() {
        var empty=UniStack.<String>EMPTY();

        assertTrue(empty.isEmpty());
        assertEquals(0,empty.getAmount());
        assertNull(empty.stack);
    }

    @Test
    @DisplayName("A resource-specific emptiness predicate is honored")
    void honorsResourceEmptinessPredicate() {
        var stack=new UniStack<>("empty",ignored->5L,"empty"::equals);

        assertTrue(stack.isEmpty());
        assertEquals(5,stack.getAmount());
    }

    @Test
    @DisplayName("Zero amount makes a stack empty even when its resource is non-empty")
    void zeroAmountMakesStackEmpty() {
        var stack=new UniStack<>("iron",ignored->0L,ignored->false);

        assertTrue(stack.isEmpty());
    }

    @Test
    @DisplayName("Changing amount preserves the resource and emptiness semantics")
    void withAmountPreservesResourceAndPredicate() {
        var original=new UniStack<>("iron",ignored->3L,ignored->false);
        var adjusted=original.withAmount(12);

        assertNotSame(original,adjusted);
        assertSame(original.stack,adjusted.stack);
        assertEquals(12,adjusted.getAmount());
        assertFalse(adjusted.isEmpty());
        assertEquals(3,original.getAmount());
    }
}
