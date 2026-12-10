package o41i.iW.api.capability;

/** A single virtual slot advertises a connection without creating, deleting or storing resources.
 * Stateless and valid for every resource type; used only by the debug machine.
 */
public final class DebugMachineStorage<T> implements IStorageCap<T> {
    public static final DebugMachineStorage<Object> INSTANCE = new DebugMachineStorage<>();

    private DebugMachineStorage() {}

    @Override public int getSlotsCount() { return 1; }
    @Override public UniStack<T> getStack(int slot) { return UniStack.EMPTY(); }
    @Override public long simulateInsert(int slot, UniStack<T> stack) { return 0; }
    @Override public long simulateExtract(int slot, UniStack<T> stack) { return 0; }
    @Override public UniStack<T> insert(int slot, UniStack<T> stack) { return UniStack.EMPTY(); }
    @Override public UniStack<T> extract(int slot, UniStack<T> stack) { return UniStack.EMPTY(); }
}
